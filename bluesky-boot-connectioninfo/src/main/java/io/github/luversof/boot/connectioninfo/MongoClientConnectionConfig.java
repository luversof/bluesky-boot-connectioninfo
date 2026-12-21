package io.github.luversof.boot.connectioninfo;

import org.bson.codecs.pojo.annotations.BsonProperty;

public class MongoClientConnectionConfig implements ConnectionConfig {

  @BsonProperty("connection")
  private String connection;

  @BsonProperty("connectionString")
  private String connectionString;

  @BsonProperty("database")
  private String database;

  @BsonProperty("userName")
  private String userName;

  @BsonProperty("password")
  private String password;

  public String getConnection() {
    return connection;
  }

  public void setConnection(String connection) {
    this.connection = connection;
  }

  public String getConnectionString() {
    return connectionString;
  }

  public void setConnectionString(String connectionString) {
    this.connectionString = connectionString;
  }

  public String getDatabase() {
    return database;
  }

  public void setDatabase(String database) {
    this.database = database;
  }

  public String getUserName() {
    return userName;
  }

  public void setUserName(String userName) {
    this.userName = userName;
  }

  public String getPassword() {
    return password;
  }

  public void setPassword(String password) {
    this.password = password;
  }

  @Override
  public String toString() {
    return "MongoClientConnectionConfig(connection="
        + this.getConnection()
        + ", connectionString="
        // properties reader는 복호화한 계정을 connectionString에 넣으므로 사용자 정보 부분도 가린다
        + (this.getConnectionString() == null
            ? null
            : this.getConnectionString().replaceFirst("//[^@/]*@", "//****@"))
        + ", database="
        + this.getDatabase()
        + ", userName="
        + this.getUserName()
        + ", password="
        + (this.getPassword() == null ? null : "****")
        + ")";
  }
}
