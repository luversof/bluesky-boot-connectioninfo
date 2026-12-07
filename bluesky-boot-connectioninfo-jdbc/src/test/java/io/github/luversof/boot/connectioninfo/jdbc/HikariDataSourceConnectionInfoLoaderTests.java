package io.github.luversof.boot.connectioninfo.jdbc;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.github.luversof.boot.connectioninfo.ConnectionInfoProperties;
import io.github.luversof.boot.connectioninfo.ConnectionInfoProperties.ConnectionInfoLoaderProperties;
import io.github.luversof.boot.connectioninfo.ConnectionInfoReader;
import io.github.luversof.boot.connectioninfo.DataSourceConnectionConfig;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

class HikariDataSourceConnectionInfoLoaderTests {

  @Test
  void appliesLoaderPropertiesToCreatedDataSource() {
    var loaderProperties = new ConnectionInfoLoaderProperties();
    // initializationFailTimeout=-1: DB 없이도 풀을 만들 수 있게 첫 연결 시도를 건너뛴다
    loaderProperties.setProperties(
        Map.of("maximumPoolSize", "5", "minimumIdle", "0", "initializationFailTimeout", "-1"));
    var loader = loader(loaderProperties);

    var connectionInfoList = loader.load(List.of("db1"));

    try {
      assertThat(connectionInfoList).hasSize(1);
      var dataSource = connectionInfoList.getFirst().getConnection();
      assertThat(dataSource.getMaximumPoolSize()).isEqualTo(5);
      assertThat(dataSource.getJdbcUrl()).isEqualTo("jdbc:mariadb://localhost:1/db1");
    } finally {
      loader.destroy();
    }
  }

  @Test
  void namesPoolAfterConnectionAndRegistersMetrics() {
    // 빈이 아닌 풀(LazyLoad)도 지표가 붙고, pool 태그로 어느 connection인지 알 수 있어야 한다
    var meterRegistry = new SimpleMeterRegistry();
    var loader = loader(withoutFirstConnection());
    loader.setMetricRegistrySupplier(() -> meterRegistry);

    var dataSource = loader.load(List.of("db1")).getFirst().getConnection();

    try {
      assertThat(dataSource.getPoolName()).isEqualTo("db1");
      assertThat(meterRegistry.find("hikaricp.connections.max").tag("pool", "db1").gauge())
          .isNotNull();
    } finally {
      loader.destroy();
    }
  }

  @Test
  void keepsConfiguredPoolNameAndSkipsMetricsWithoutRegistry() {
    var loaderProperties = withoutFirstConnection();
    loaderProperties.setConnectionProperties(Map.of("db1", Map.of("poolName", "custom")));
    var loader = loader(loaderProperties);

    var dataSource = loader.load(List.of("db1")).getFirst().getConnection();

    try {
      assertThat(dataSource.getPoolName()).isEqualTo("custom");
      assertThat(dataSource.getMetricRegistry()).isNull();
    } finally {
      loader.destroy();
    }
  }

  /** initializationFailTimeout=-1: DB 없이도 풀을 만들 수 있게 첫 연결 시도를 건너뛴다 */
  private static ConnectionInfoLoaderProperties withoutFirstConnection() {
    var loaderProperties = new ConnectionInfoLoaderProperties();
    loaderProperties.setProperties(Map.of("minimumIdle", "0", "initializationFailTimeout", "-1"));
    return loaderProperties;
  }

  @Test
  void usesHikariDefaultsWithoutLoaderProperties() {
    var loader = loader(new ConnectionInfoLoaderProperties());

    assertThat(loader.createHikariConfig("db1").getMaximumPoolSize())
        .isEqualTo(new com.zaxxer.hikari.HikariConfig().getMaximumPoolSize());
  }

  @Test
  void doesNotFailFastUnlessConfigured() {
    // 대상 DB 하나가 내려가 있어도 풀 생성(앱 기동)이 실패하지 않아야 한다
    var loader = loader(new ConnectionInfoLoaderProperties());
    assertThat(loader.createHikariConfig("db1").getInitializationFailTimeout()).isEqualTo(-1);
    var dataSource = loader.load(List.of("db1")).getFirst().getConnection();
    loader.destroy();
    assertThat(dataSource.isClosed()).isTrue();

    var failFast = new ConnectionInfoLoaderProperties();
    failFast.setProperties(Map.of("initializationFailTimeout", "1"));
    assertThat(loader(failFast).createHikariConfig("db1").getInitializationFailTimeout())
        .isEqualTo(1);
  }

  @Test
  void connectionPropertiesOverrideLoaderPropertiesForThatConnectionOnly() {
    var loaderProperties = new ConnectionInfoLoaderProperties();
    loaderProperties.setProperties(Map.of("maximumPoolSize", "5", "minimumIdle", "1"));
    loaderProperties.setConnectionProperties(Map.of("db1", Map.of("maximumPoolSize", "20")));
    var loader = loader(loaderProperties);

    var db1 = loader.createHikariConfig("DB1");
    assertThat(db1.getMaximumPoolSize()).isEqualTo(20);
    assertThat(db1.getMinimumIdle()).isEqualTo(1);
    assertThat(loader.createHikariConfig("db2").getMaximumPoolSize()).isEqualTo(5);
  }

  @Test
  void connectionPropertiesApplyWithoutLoaderProperties() {
    var loaderProperties = new ConnectionInfoLoaderProperties();
    loaderProperties.setConnectionProperties(Map.of("db1", Map.of("maximumPoolSize", "20")));
    var loader = loader(loaderProperties);

    assertThat(loader.createHikariConfig("db1").getMaximumPoolSize()).isEqualTo(20);
    assertThat(loader.createHikariConfig("db2").getMaximumPoolSize())
        .isEqualTo(new com.zaxxer.hikari.HikariConfig().getMaximumPoolSize());
  }

  @Test
  void emptyConnectionListSkipsReaders() {
    // 빈 목록으로 리더를 부르면 "IN ()" SQL 오류가 나므로 리더까지 가면 안 된다
    ConnectionInfoReader<DataSourceConnectionConfig> failingReader =
        new ConnectionInfoReader<>() {
          @Override
          public String getReaderKey() {
            return "failing";
          }

          @Override
          public List<DataSourceConnectionConfig> readConnectionConfigList(
              List<String> connectionList) {
            throw new AssertionError("reader must not be called");
          }
        };
    var loader =
        new HikariDataSourceConnectionInfoLoader(
            new ConnectionInfoProperties(), List.of(failingReader));

    assertThat(loader.load(List.of())).isEmpty();
  }

  private static HikariDataSourceConnectionInfoLoader loader(
      ConnectionInfoLoaderProperties loaderProperties) {
    var connectionInfoProperties = new ConnectionInfoProperties();
    connectionInfoProperties.getLoaders().put("hikaridatasource", loaderProperties);
    ConnectionInfoReader<DataSourceConnectionConfig> reader =
        new ConnectionInfoReader<>() {
          @Override
          public String getReaderKey() {
            return "test";
          }

          @Override
          public List<DataSourceConnectionConfig> readConnectionConfigList(
              List<String> connectionList) {
            return connectionList.stream()
                .map(connection -> {
                  var config = new DataSourceConnectionConfig();
                  config.setConnection(connection);
                  config.setUrl("jdbc:mariadb://localhost:1/" + connection);
                  config.setUsername("user");
                  config.setPassword("password");
                  return config;
                })
                .toList();
          }
        };
    return new HikariDataSourceConnectionInfoLoader(connectionInfoProperties, List.of(reader));
  }
}
