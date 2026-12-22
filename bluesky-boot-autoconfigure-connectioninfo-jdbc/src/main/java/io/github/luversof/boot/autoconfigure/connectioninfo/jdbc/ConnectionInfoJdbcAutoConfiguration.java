package io.github.luversof.boot.autoconfigure.connectioninfo.jdbc;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import javax.sql.DataSource;

import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import org.springframework.util.ClassUtils;

import com.microsoft.sqlserver.jdbc.SQLServerDriver;
import com.zaxxer.hikari.HikariDataSource;

import io.github.luversof.boot.autoconfigure.connectioninfo.ConnectionInfoAutoConfiguration;
import io.github.luversof.boot.connectioninfo.ConnectionInfo;
import io.github.luversof.boot.connectioninfo.ConnectionInfoLoader;
import io.github.luversof.boot.connectioninfo.ConnectionInfoProperties;
import io.github.luversof.boot.connectioninfo.ConnectionInfoReader;
import io.github.luversof.boot.connectioninfo.ConnectionInfoRegistry;
import io.github.luversof.boot.connectioninfo.DataSourceConnectionConfig;
import io.github.luversof.boot.connectioninfo.jdbc.HikariDataSourceConnectionInfoLoader;
import io.github.luversof.boot.connectioninfo.jdbc.MariaDbDataSourceConnectionInfoReader;
import io.github.luversof.boot.connectioninfo.jdbc.MysqlDataSourceConnectionInfoReader;
import io.github.luversof.boot.connectioninfo.jdbc.PostgreSQLDataSourceConnectionInfoReader;
import io.github.luversof.boot.connectioninfo.jdbc.SQLServerDataSourceConnectionInfoReader;

@AutoConfiguration(
    value = "blueskyBootConnectionInfoJdbcAutoConfiguration",
    before = {DataSourceAutoConfiguration.class, ConnectionInfoAutoConfiguration.class})
@ConditionalOnClass({DataSource.class, EmbeddedDatabaseType.class, HikariDataSource.class})
// ConnectionInfoProperties를 등록하는 ConnectionInfoAutoConfiguration과 같은 스위치. 꺼지면 loader가 의존 빈 없이 실패한다.
@ConditionalOnProperty(
    prefix = "bluesky-boot.connection-info",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
public class ConnectionInfoJdbcAutoConfiguration {

  private static final String METER_REGISTRY_CLASS_NAME =
      "io.micrometer.core.instrument.MeterRegistry";

  @Configuration(proxyBeanMethods = false)
  @ConditionalOnClass({
    DataSource.class,
    JdbcTemplate.class,
    HikariDataSource.class,
    org.mariadb.jdbc.Driver.class
  })
  static class MariaDbDataSourceConnectionInfoConfiguration {

    @Bean
    @ConditionalOnProperty(
        prefix = "bluesky-boot.connection-info.readers",
        name = "mariadb-datasource.enabled",
        havingValue = "true")
    MariaDbDataSourceConnectionInfoReader mariaDbDataSourceConnectionInfoReader(
        ConnectionInfoProperties connectionInfoProperties) {
      return new MariaDbDataSourceConnectionInfoReader(connectionInfoProperties);
    }
  }

  @Configuration(proxyBeanMethods = false)
  @ConditionalOnClass({
    DataSource.class,
    JdbcTemplate.class,
    HikariDataSource.class,
    SQLServerDriver.class
  })
  static class SQLServerDataSourceConnectionInfoConfiguration {

    @Bean
    @ConditionalOnProperty(
        prefix = "bluesky-boot.connection-info.readers",
        name = "sqlserver-datasource.enabled",
        havingValue = "true")
    SQLServerDataSourceConnectionInfoReader sqlServerDataSourceConnectionInfoReader(
        ConnectionInfoProperties connectionInfoProperties) {
      return new SQLServerDataSourceConnectionInfoReader(connectionInfoProperties);
    }
  }

  @Configuration(proxyBeanMethods = false)
  @ConditionalOnClass({
    DataSource.class,
    JdbcTemplate.class,
    HikariDataSource.class,
    com.mysql.cj.jdbc.Driver.class
  })
  static class MysqlDbDataSourceConnectionInfoConfiguration {

    @Bean
    @ConditionalOnProperty(
        prefix = "bluesky-boot.connection-info.readers",
        name = "mysql-datasource.enabled",
        havingValue = "true")
    MysqlDataSourceConnectionInfoReader mysqlDataSourceConnectionInfoReader(
        ConnectionInfoProperties connectionInfoProperties) {
      return new MysqlDataSourceConnectionInfoReader(connectionInfoProperties);
    }
  }

  @Configuration(proxyBeanMethods = false)
  @ConditionalOnClass({
    DataSource.class,
    JdbcTemplate.class,
    HikariDataSource.class,
    org.postgresql.Driver.class
  })
  static class PostgreSQLDataSourceConnectionInfoConfiguration {

    @Bean
    @ConditionalOnProperty(
        prefix = "bluesky-boot.connection-info.readers",
        name = "postgresql-datasource.enabled",
        havingValue = "true")
    PostgreSQLDataSourceConnectionInfoReader postgreSQLDataSourceConnectionInfoReader(
        ConnectionInfoProperties connectionInfoProperties) {
      return new PostgreSQLDataSourceConnectionInfoReader(connectionInfoProperties);
    }
  }

  @Bean
  @ConditionalOnProperty(
      prefix = "bluesky-boot.connection-info.loaders",
      name = "hikaridatasource.enabled",
      havingValue = "true")
  HikariDataSourceConnectionInfoLoader hikariDataSourceConnectionInfoLoader(
      ConnectionInfoProperties connectionInfoProperties,
      List<ConnectionInfoReader<DataSourceConnectionConfig>> connectionInfoReaderList,
      ListableBeanFactory beanFactory) {
    var loader =
        new HikariDataSourceConnectionInfoLoader(
            connectionInfoProperties, connectionInfoReaderList);
    // micrometer가 있으면 모든 풀(LazyLoad로 만든 풀 포함)에 hikaricp 지표를 붙인다. 클래스 이름으로 찾아 micrometer 없는 앱도 쓴다.
    var classLoader = ClassUtils.getDefaultClassLoader();
    if (ClassUtils.isPresent(METER_REGISTRY_CLASS_NAME, classLoader)) {
      var meterRegistryType = ClassUtils.resolveClassName(METER_REGISTRY_CLASS_NAME, classLoader);
      loader.setMetricRegistrySupplier(
          () -> beanFactory.getBeanProvider(meterRegistryType).getIfAvailable());
    }
    return loader;
  }

  @Configuration(proxyBeanMethods = false)
  @ConditionalOnProperty(
      prefix = "bluesky-boot.connection-info.loaders",
      name = "hikaridatasource.enabled",
      havingValue = "true")
  @Import(ConnectionInfoDataSourceBeanRegistrar.class)
  static class DataSourceBeanConfiguration {}

  @Bean
  <T extends HikariDataSource, C extends DataSourceConnectionConfig>
      ConnectionInfoRegistry<T> dataSourceConnectionInfoRegistry(
          List<ConnectionInfoLoader<T, C>> connectionInfoLoaderList) {
    // LazyLoad(ConnectionInfoUtil.getConnection)로 런타임에 추가될 수 있어 조회/추가가 동시에 일어난다.
    var connectionInfoList = new CopyOnWriteArrayList<ConnectionInfo<T>>();
    connectionInfoLoaderList.forEach(
        connectionInfoLoader -> connectionInfoList.addAll(connectionInfoLoader.load()));
    return () -> connectionInfoList;
  }
}
