package io.github.luversof.boot.connectioninfo.jdbc;

import java.sql.Driver;

import io.github.luversof.boot.connectioninfo.ConnectionInfoProperties;
import io.github.luversof.boot.connectioninfo.DataSourceConnectionConfig;

public class SQLServerDataSourceConnectionInfoReader
    extends AbstractDataSourceConnectionInfoReader<DataSourceConnectionConfig> {

  protected String readerKey = "sqlserver-datasource";

  protected Driver readerDriver = new com.microsoft.sqlserver.jdbc.SQLServerDriver();

  public SQLServerDataSourceConnectionInfoReader(
      ConnectionInfoProperties connectionInfoProperties) {
    super(connectionInfoProperties);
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
