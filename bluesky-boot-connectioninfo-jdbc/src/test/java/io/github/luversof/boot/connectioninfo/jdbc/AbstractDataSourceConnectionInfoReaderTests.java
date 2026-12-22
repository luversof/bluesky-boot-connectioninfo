package io.github.luversof.boot.connectioninfo.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Driver;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;

import io.github.luversof.boot.connectioninfo.ConnectionInfoProperties;
import io.github.luversof.boot.connectioninfo.ConnectionInfoProperties.ConnectionInfoReaderProperties;
import io.github.luversof.boot.connectioninfo.ConnectionInfoReader;
import io.github.luversof.boot.connectioninfo.DataSourceConnectionConfig;

/** 기본 쿼리를 쓰는 reader를 실제 DB 대신 H2 호환 모드에서 돌린다. */
class AbstractDataSourceConnectionInfoReaderTests {

  private static final Path SCHEMA_DIRECTORY =
      Path.of(
          "../bluesky-boot-connectioninfo/src/main/java/io/github/luversof/boot/connectioninfo");

  @Test
  void mariaDbReaderReadsRequestedRows() throws IOException {
    assertReadsRequestedRows(
        "mariadb-datasource",
        "MariaDB",
        "schema-create-mariadb-datasource.sql",
        properties ->
            new MariaDbDataSourceConnectionInfoReader(properties) {
              @Override
              public Driver getReaderDriver() {
                return new org.h2.Driver();
              }
            });
  }

  @Test
  void mysqlReaderReadsRequestedRows() throws IOException {
    assertReadsRequestedRows(
        "mysql-datasource",
        "MySQL",
        "schema-create-mariadb-datasource.sql",
        properties ->
            new MysqlDataSourceConnectionInfoReader(properties) {
              @Override
              protected Driver getReaderDriver() {
                return new org.h2.Driver();
              }
            });
  }

  @Test
  void sqlServerReaderReadsRequestedRows() throws IOException {
    assertReadsRequestedRows(
        "sqlserver-datasource",
        "MSSQLServer",
        "schema-create-sqlserver-datasource.sql",
        properties ->
            new SQLServerDataSourceConnectionInfoReader(properties) {
              @Override
              public Driver getReaderDriver() {
                return new org.h2.Driver();
              }
            });
  }

  private static void assertReadsRequestedRows(
      String readerKey,
      String h2Mode,
      String schema,
      Function<ConnectionInfoProperties, ConnectionInfoReader<DataSourceConnectionConfig>>
          readerFactory)
      throws IOException {
    // DATABASE_TO_UPPER=FALSE: 리눅스 MySQL처럼 테이블 이름의 대소문자까지 맞아야 조회된다.
    String url =
        "jdbc:h2:mem:%s;MODE=%s;DATABASE_TO_UPPER=FALSE;DB_CLOSE_DELAY=-1"
            .formatted(readerKey, h2Mode);
    var jdbcTemplate =
        new JdbcTemplate(new SimpleDriverDataSource(new org.h2.Driver(), url, "meta", "secret"));
    // 첫 문장만 실행한다. SQL Server 스크립트의 두 번째 문장이 쓰는 ISJSON은 H2에 없다.
    jdbcTemplate.execute(Files.readString(SCHEMA_DIRECTORY.resolve(schema)).split(";")[0]);
    for (var connection : List.of("db_stock", "db_member", "db_other")) {
      jdbcTemplate.update(
          """
          INSERT INTO DataSourceConnectionConfig (connection, url, username, password)
          VALUES (?, ?, ?, ?)
          """,
          connection,
          connection + "-url",
          connection + "-username",
          connection + "-password");
    }
    var readerProperties = new ConnectionInfoReaderProperties();
    readerProperties.setProperties(Map.of("url", url, "username", "meta", "password", "secret"));
    var connectionInfoProperties = new ConnectionInfoProperties();
    connectionInfoProperties.getReaders().put(readerKey, readerProperties);

    var connectionConfigList =
        readerFactory
            .apply(connectionInfoProperties)
            .readConnectionConfigList(List.of("db_stock", "db_member", "missing"));

    assertThat(connectionConfigList)
        .extracting(
            DataSourceConnectionConfig::getConnection,
            DataSourceConnectionConfig::getUrl,
            DataSourceConnectionConfig::getUsername,
            DataSourceConnectionConfig::getPassword)
        .containsExactlyInAnyOrder(
            tuple("db_stock", "db_stock-url", "db_stock-username", "db_stock-password"),
            tuple("db_member", "db_member-url", "db_member-username", "db_member-password"));
  }
}
