package io.github.luversof.boot.connectioninfo;

/**
 * connection info가 최종적으로 생성하려고 하는 대상 객체
 *
 * @param <T>
 */
public class ConnectionInfo<T> {

  /** connection info key */
  private final ConnectionInfoKey key;

  /** connection 객체 */
  private final T connection;

  public ConnectionInfo(ConnectionInfoKey key, T connection) {
    this.key = key;
    this.connection = connection;
  }

  public ConnectionInfoKey getKey() {
    return key;
  }

  public T getConnection() {
    return connection;
  }

  @Override
  public String toString() {
    return "ConnectionInfo(key=" + this.getKey() + ", connection=" + this.getConnection() + ")";
  }
}
