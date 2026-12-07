package io.github.luversof.boot.connectioninfo.jdbc;

import java.sql.Driver;

import io.github.luversof.boot.connectioninfo.ConnectionInfoProperties;
import io.github.luversof.boot.connectioninfo.DataSourceConnectionConfig;

public class MariaDbDataSourceConnectionInfoReader
    extends AbstractDataSourceConnectionInfoReader<DataSourceConnectionConfig> {

  protected String readerKey = "mariadb-datasource";

  protected Driver readerDriver = new org.mariadb.jdbc.Driver();

  public MariaDbDataSourceConnectionInfoReader(ConnectionInfoProperties connectionInfoProperties) {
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
