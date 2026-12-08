package io.github.luversof.boot.connectioninfo.jdbc;

import java.sql.Driver;
import java.util.List;
import java.util.Locale;

import org.jspecify.annotations.NonNull;

import io.github.luversof.boot.connectioninfo.ConnectionInfoProperties;
import io.github.luversof.boot.connectioninfo.DataSourceConnectionConfig;

public class PostgreSQLDataSourceConnectionInfoReader
    extends AbstractDataSourceConnectionInfoReader<DataSourceConnectionConfig> {

  protected String readerKey = "postgresql-datasource";

  protected Driver readerDriver = new org.postgresql.Driver();

  public PostgreSQLDataSourceConnectionInfoReader(
      ConnectionInfoProperties connectionInfoProperties) {
    super(connectionInfoProperties);
    this.readerQuery =
        """
        SELECT connection, url, username, password
        FROM "DataSourceConnectionConfig"
        WHERE lower(connection) IN ({0})
        """;
  }

  /** Postgres는 문자열 비교가 대소문자를 구분하므로 registry처럼 대소문자를 무시하도록 양쪽을 소문자로 비교한다. */
  @Override
  public List<DataSourceConnectionConfig> readConnectionConfigList(
      @NonNull List<String> connectionList) {
    return super.readConnectionConfigList(
        connectionList.stream().map(connection -> connection.toLowerCase(Locale.ROOT)).toList());
  }

  @Override
  public String getReaderKey() {
    return readerKey;
  }

  @Override
  public Driver getReaderDriver() {
    return readerDriver;
  }
}
