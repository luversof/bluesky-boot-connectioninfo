package io.github.luversof.boot.connectioninfo.jdbc;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Driver;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;
import org.springframework.security.crypto.encrypt.Encryptors;

import io.github.luversof.boot.connectioninfo.ConnectionInfoProperties;
import io.github.luversof.boot.connectioninfo.ConnectionInfoProperties.ConnectionInfoReaderProperties;
import io.github.luversof.boot.security.crypto.factory.TextEncryptorFactories;

/** Postgres 대신 H2(PostgreSQL 모드)에서 reader의 실제 쿼리를 돌린다. */
class PostgreSQLDataSourceConnectionInfoReaderTests {

  private static final String URL =
      "jdbc:h2:mem:meta;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";

  private static final Path SCHEMA =
      Path.of(
          "../bluesky-boot-connectioninfo/src/main/java/io/github/luversof/boot/connectioninfo",
          "schema-create-postgresql-datasource.sql");

  @Test
  void readsRequestedRowsIgnoringCaseWithEncryptedMetaAccount() throws IOException {
    var jdbcTemplate =
        new JdbcTemplate(new SimpleDriverDataSource(new org.h2.Driver(), URL, "meta", "secret"));
    jdbcTemplate.execute(Files.readString(SCHEMA));
    for (var connection : List.of("db_Stock", "db_other")) {
      jdbcTemplate.update(
          """
          INSERT INTO "DataSourceConnectionConfig" (connection, url, username, password)
          VALUES (?, ?, 'user', 'password')
          """,
          connection,
          "jdbc:postgresql://localhost/" + connection);
    }
    TextEncryptorFactories.getDelegatingTextEncryptor()
        .addTextEncryptor("noop", Encryptors.noOpText());

    var connectionConfigList = reader().readConnectionConfigList(List.of("DB_STOCK", "missing"));

    assertThat(connectionConfigList).hasSize(1);
    var connectionConfig = connectionConfigList.getFirst();
    assertThat(connectionConfig.getConnection()).isEqualTo("db_Stock");
    assertThat(connectionConfig.getUrl()).isEqualTo("jdbc:postgresql://localhost/db_Stock");
    assertThat(connectionConfig.getUsername()).isEqualTo("user");
    assertThat(connectionConfig.getPassword()).isEqualTo("password");
  }

  private static PostgreSQLDataSourceConnectionInfoReader reader() {
    var readerProperties = new ConnectionInfoReaderProperties();
    readerProperties.setProperties(
        Map.of("url", URL, "username", "{noop}meta", "password", "{noop}secret"));
    var connectionInfoProperties = new ConnectionInfoProperties();
    connectionInfoProperties.getReaders().put("postgresql-datasource", readerProperties);
    return new PostgreSQLDataSourceConnectionInfoReader(connectionInfoProperties) {
      @Override
      public Driver getReaderDriver() {
        return new org.h2.Driver();
      }
    };
  }
}
