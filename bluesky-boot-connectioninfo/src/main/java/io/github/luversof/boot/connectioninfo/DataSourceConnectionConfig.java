package io.github.luversof.boot.connectioninfo;

public class DataSourceConnectionConfig implements ConnectionConfig {

  private String connection;

  private String url;

  private String username;

  private String password;

  public String getConnection() {
    return connection;
  }

  public void setConnection(String connection) {
    this.connection = connection;
  }

  public String getUrl() {
    return url;
  }

  public void setUrl(String url) {
    this.url = url;
  }

  public String getUsername() {
    return username;
  }

  public void setUsername(String username) {
    this.username = username;
  }

  public String getPassword() {
    return password;
  }

  public void setPassword(String password) {
    this.password = password;
  }

  @Override
  public String toString() {
    return "DataSourceConnectionConfig(connection="
        + this.getConnection()
        + ", url="
        + this.getUrl()
        + ", username="
        + this.getUsername()
        + ", password="
        + (this.getPassword() == null ? null : "****")
        + ")";
  }
}
