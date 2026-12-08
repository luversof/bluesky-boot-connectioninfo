package io.github.luversof.boot.connectioninfo.jdbc;

import java.util.List;
import java.util.Properties;
import java.util.function.Supplier;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import io.github.luversof.boot.connectioninfo.AbstractConnectionInfoLoader;
import io.github.luversof.boot.connectioninfo.ConnectionInfo;
import io.github.luversof.boot.connectioninfo.ConnectionInfoKey;
import io.github.luversof.boot.connectioninfo.ConnectionInfoProperties;
import io.github.luversof.boot.connectioninfo.ConnectionInfoReader;
import io.github.luversof.boot.connectioninfo.DataSourceConnectionConfig;
import io.github.luversof.boot.security.crypto.factory.TextEncryptorFactories;

public class HikariDataSourceConnectionInfoLoader
    extends AbstractConnectionInfoLoader<HikariDataSource, DataSourceConnectionConfig> {

  protected String loaderKey = "hikaridatasource";

  /** Micrometer MeterRegistry(Hikari setMetricRegistry가 받는 타입). micrometer가 없어도 쓰도록 Object로 받는다. */
  private Supplier<Object> metricRegistrySupplier = () -> null;

  public HikariDataSourceConnectionInfoLoader(
      ConnectionInfoProperties connectionInfoProperties,
      List<ConnectionInfoReader<DataSourceConnectionConfig>> connectionInfoReaderList) {
    super(connectionInfoProperties, connectionInfoReaderList);
  }

  @Override
  public String getLoaderKey() {
    return loaderKey;
  }

  /**
   * 풀을 만들 때 연결할 MeterRegistry를 정한다. 빈이 아닌 풀(LazyLoad로 만든 풀)도 hikaricp 지표가 붙는다. 풀마다 그때 꺼내므로
   * MeterRegistry 빈을 늦게 찾아도 된다.
   */
  public void setMetricRegistrySupplier(Supplier<Object> metricRegistrySupplier) {
    this.metricRegistrySupplier = metricRegistrySupplier;
  }

  @Override
  protected ConnectionInfo<HikariDataSource> createConnectionInfo(
      DataSourceConnectionConfig connectionConfig) {
    var config = createHikariConfig(connectionConfig.getConnection());
    // 지표 pool 태그와 로그에서 connection을 알아보도록 기본 이름(HikariPool-1) 대신 connection 이름을 쓴다
    if (config.getPoolName() == null) {
      config.setPoolName(connectionConfig.getConnection());
    }
    var metricRegistry = metricRegistrySupplier.get();
    if (metricRegistry != null
        && config.getMetricRegistry() == null
        && config.getMetricsTrackerFactory() == null) {
      config.setMetricRegistry(metricRegistry);
    }
    var textEncryptor = TextEncryptorFactories.getDelegatingTextEncryptor();
    config.setJdbcUrl(connectionConfig.getUrl());
    config.setUsername(textEncryptor.decrypt(connectionConfig.getUsername()));
    config.setPassword(textEncryptor.decrypt(connectionConfig.getPassword()));
    var hikariDataSource = new HikariDataSource(config);
    return new ConnectionInfo<>(
        new ConnectionInfoKey(getLoaderKey(), connectionConfig.getConnection()), hikariDataSource);
  }

  /**
   * loaders.hikaridatasource.properties.* 를 HikariConfig 속성 이름 그대로 적용한다(예: maximumPoolSize=5). 그 위에
   * connection-properties.{connection}.* 로 connection 하나의 설정을 덮어쓴다. 지정하지 않으면 HikariCP
   * 기본값(connection마다 연결 10개 유지)을 쓴다.
   */
  HikariConfig createHikariConfig(String connection) {
    var loaderProperties =
        (connectionInfoProperties == null || connectionInfoProperties.getLoaders() == null)
            ? null
            : connectionInfoProperties.getLoaders().get(getLoaderKey());
    var properties = new Properties();
    if (loaderProperties == null) {
      return withoutFailFast(new HikariConfig(), properties);
    }
    if (loaderProperties.getProperties() != null) {
      properties.putAll(loaderProperties.getProperties());
    }
    if (loaderProperties.getConnectionProperties() != null) {
      // registry처럼 connection 이름은 대소문자를 구분하지 않는다
      loaderProperties.getConnectionProperties().entrySet().stream()
          .filter(entry -> entry.getKey().equalsIgnoreCase(connection))
          .findFirst()
          .ifPresent(entry -> properties.putAll(entry.getValue()));
    }
    return withoutFailFast(
        properties.isEmpty() ? new HikariConfig() : new HikariConfig(properties), properties);
  }

  /**
   * initializationFailTimeout을 지정하지 않았으면 -1로 둔다. HikariCP 기본값(1)은 풀을 만들 때 바로 연결해 실패하면 예외를 던지므로 대상
   * DB 하나만 내려가 있어도 앱 기동이 실패한다. Spring Boot DataSource처럼 첫 사용 때 연결한다.
   */
  private static HikariConfig withoutFailFast(HikariConfig config, Properties properties) {
    if (!properties.containsKey("initializationFailTimeout")) {
      config.setInitializationFailTimeout(-1);
    }
    return config;
  }
}
