# Bluesky Boot AutoConfigure ConnectionInfo JDBC

Spring Boot 자동 구성 모듈로, 데이터베이스에서 JDBC DataSource 연결 정보를 동적으로 로드하고 관리하는 기능을 제공합니다.

## 개요

이 모듈은 다음과 같은 기능을 제공합니다:

- **동적 DataSource 연결 정보 로드**: 데이터베이스에서 연결 정보를 읽어와 런타임에 DataSource 생성
- **다중 데이터베이스 지원**: MySQL, MariaDB, PostgreSQL, SQL Server 지원
- **HikariCP 통합**: HikariDataSource를 통한 고성능 커넥션 풀링
- **암호화된 자격증명**: 비밀번호 등 민감한 정보의 암호화 저장 및 복호화
- **Spring Boot 자동 구성**: 조건부 Bean 등록으로 간편한 설정

## 아키텍처

### 핵심 컴포넌트

1. **ConnectionInfoReader**: 데이터베이스에서 연결 정보를 읽는 인터페이스
2. **ConnectionInfoLoader**: 연결 정보를 기반으로 실제 DataSource를 생성하는 인터페이스
3. **ConnectionInfoRegistry**: 생성된 연결 정보들을 관리하는 레지스트리

### 클래스 구조

```
AbstractDataSourceConnectionInfoReader
├── MysqlDataSourceConnectionInfoReader
├── MariaDbDataSourceConnectionInfoReader
├── PostgreSQLDataSourceConnectionInfoReader
└── SQLServerDataSourceConnectionInfoReader

AbstractConnectionInfoLoader
└── HikariDataSourceConnectionInfoLoader
```

## 설정

### application.properties 설정 예시

```properties
# MariaDB DataSource Reader 활성화
bluesky-boot.connection-info.readers.mariadb-datasource.enabled=true
bluesky-boot.connection-info.readers.mariadb-datasource.properties.url=jdbc:mariadb://localhost:3306/connection_info
bluesky-boot.connection-info.readers.mariadb-datasource.properties.username={text}encrypted_username
bluesky-boot.connection-info.readers.mariadb-datasource.properties.password={text}encrypted_password

# HikariDataSource Loader 활성화
bluesky-boot.connection-info.loaders.hikaridatasource.enabled=true
bluesky-boot.connection-info.loaders.hikaridatasource.connections.app1=connection1,connection2
bluesky-boot.connection-info.loaders.hikaridatasource.connections.app2=connection3,connection4
# (선택) 모든 HikariDataSource에 적용할 HikariConfig 속성. 이름은 HikariConfig 속성 그대로(camelCase) 쓴다.
# 지정하지 않으면 HikariCP 기본값(connection마다 연결 10개 유지)을 쓴다.
# 단 initializationFailTimeout만은 기본이 -1이다: 풀을 만들 때 연결하지 않아, 대상 DB가 내려가 있어도 기동이 계속된다.
# 기동 때 연결을 확인하려면 initializationFailTimeout=1 을 지정한다.
bluesky-boot.connection-info.loaders.hikaridatasource.properties.maximumPoolSize=5
bluesky-boot.connection-info.loaders.hikaridatasource.properties.minimumIdle=1
# (선택) connection 하나에만 적용할 속성. key는 connection 이름이고, 위의 공통 속성을 덮어쓴다.
bluesky-boot.connection-info.loaders.hikaridatasource.connection-properties.connection1.maximumPoolSize=20
```

`connections.<alias>=<connection>`의 alias(위의 `app1`)는 코드에서 connection 이름 대신 쓸 수 있습니다.
`ConnectionInfoUtil.getConnection("app1", DataSource.class)`는 `connection1`을 반환합니다. alias가 여러 connection을 가리키면 첫 번째를 씁니다. alias도 connection 이름처럼 대소문자를 구분하지 않습니다.

alias마다 `<alias>DataSource` 이름의 `HikariDataSource` 빈도 등록됩니다(위 예시는 `app1DataSource`, `app2DataSource`).
`@Qualifier("app1DataSource") DataSource dataSource`로 주입할 수 있고, 빈이므로 Spring Boot가 hikaricp 지표와 DB health를 붙입니다.
- 같은 이름의 빈이 이미 있으면 등록하지 않습니다.
- 이 빈이 등록되면 Spring Boot는 `spring.datasource.*`로 기본 `dataSource` 빈을 만들지 않습니다. 둘 다 필요하면 `dataSource` 빈을 직접 등록합니다.
- connection을 만들지 못했으면(메타 DB에 없음) 경고 로그만 남기고 빈을 만들지 않습니다. 기동은 계속됩니다.
- 풀은 Loader가 닫으므로 Spring이 따로 닫지 않습니다.

풀 이름(`poolName`)은 connection 이름입니다(설정에 `poolName`이 있으면 그 값). micrometer `MeterRegistry` 빈이 있으면
빈이 아닌 풀(`ConnectionInfoUtil`로 실행 중에 만든 풀)까지 모든 풀에 `hikaricp_*{pool="<connection>"}` 지표가 붙습니다.

### 데이터베이스 스키마

연결 정보를 저장할 `DataSourceConnectionConfig` 테이블이 필요합니다. 메타 DB 종류에 맞는 스크립트로 만듭니다:

- MySQL, MariaDB: [schema-create-mariadb-datasource.sql](../bluesky-boot-connectioninfo/src/main/java/io/github/luversof/boot/connectioninfo/schema-create-mariadb-datasource.sql)
- PostgreSQL: [schema-create-postgresql-datasource.sql](../bluesky-boot-connectioninfo/src/main/java/io/github/luversof/boot/connectioninfo/schema-create-postgresql-datasource.sql)
- SQL Server: [schema-create-sqlserver-datasource.sql](../bluesky-boot-connectioninfo/src/main/java/io/github/luversof/boot/connectioninfo/schema-create-sqlserver-datasource.sql)

### 데이터 예시

PostgreSQL에서는 테이블 이름을 `"DataSourceConnectionConfig"`처럼 큰따옴표로 감쌉니다.

```sql
INSERT INTO DataSourceConnectionConfig (connection, url, username, password) VALUES
('app-db', 'jdbc:mariadb://localhost:3306/app_db', '{text}encrypted_user', '{text}encrypted_pass'),
('report-db', 'jdbc:postgresql://localhost:5432/report_db', '{text}encrypted_user', '{text}encrypted_pass');
```

## 사용법

### 1. 의존성 추가

```xml
<dependency>
    <groupId>io.github.luversof</groupId>
    <artifactId>bluesky-boot-autoconfigure-connectioninfo-jdbc</artifactId>
    <version>${currentVersion}</version>
</dependency>
```

### 2. DataSource 주입 및 사용

설정에 적은 alias는 `<alias>DataSource` 빈으로 주입합니다(위 예시의 `app1`).

```java
@Configuration
public class App1JdbcConfig {

    @Bean
    JdbcTemplate app1JdbcTemplate(@Qualifier("app1DataSource") DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }

    // 트랜잭션 매니저와 JDBC 작업이 같은 DataSource 객체를 써야 같은 트랜잭션에 묶인다
    @Bean
    PlatformTransactionManager app1TransactionManager(@Qualifier("app1DataSource") DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }
}
```

설정에 미리 적지 않은 connection은 실행 중에 이름으로 꺼냅니다. 처음 보는 이름이면 메타 DB에서 읽어 풀을 만들고 registry에 올립니다.
없는 connection이면 `null`을 돌려줍니다.

```java
DataSource dataSource = ConnectionInfoUtil.getConnection("report-db", DataSource.class);
```

## 지원 데이터베이스

### MySQL
- **Reader Key**: `mysql-datasource`
- **Driver**: `com.mysql.cj.jdbc.Driver`
- **URL 형식**: `jdbc:mysql://host:port/database`

### MariaDB
- **Reader Key**: `mariadb-datasource`
- **Driver**: `org.mariadb.jdbc.Driver`
- **URL 형식**: `jdbc:mariadb://host:port/database`

### PostgreSQL
- **Reader Key**: `postgresql-datasource`
- **Driver**: `org.postgresql.Driver`
- **URL 형식**: `jdbc:postgresql://host:port/database`

### SQL Server
- **Reader Key**: `sqlserver-datasource`
- **Driver**: `com.microsoft.sqlserver.jdbc.SQLServerDriver`
- **URL 형식**: `jdbc:sqlserver://host:port;databaseName=database`

## 보안

### 암호화된 자격증명

이 모듈은 `bluesky-boot-crypto`와 통합되어 데이터베이스 자격증명을 암호화하여 저장할 수 있습니다:

```properties
# 암호화된 값 사용
bluesky-boot.connection-info.readers.mariadb-datasource.properties.username={text}AQB...
bluesky-boot.connection-info.readers.mariadb-datasource.properties.password={text}AQC...
```

암호화 키 설정은 [루트 README의 보안 고려사항](../README.md#보안-고려사항)을 참고하세요.

### 설정 파일 보안

- 민감한 정보는 반드시 암호화하여 저장
- 환경변수나 외부 설정 서버 사용 권장
- 프로덕션 환경에서는 별도의 Key Management Service 사용

## 확장

### 커스텀 데이터베이스 지원

새로운 데이터베이스를 지원하려면 `AbstractDataSourceConnectionInfoReader`를 확장합니다:

```java
public class CustomDatabaseConnectionInfoReader
    extends AbstractDataSourceConnectionInfoReader<DataSourceConnectionConfig> {

    public CustomDatabaseConnectionInfoReader(ConnectionInfoProperties properties) {
        super(properties);
    }

    @Override
    public String getReaderKey() {
        return "custom-database";
    }

    @Override
    protected Driver getReaderDriver() {
        return new com.custom.jdbc.Driver();
    }
}
```

### 커스텀 DataSource 구현

다른 DataSource 구현체를 사용하려면 `AbstractConnectionInfoLoader`를 확장합니다:

```java
public class CustomDataSourceConnectionInfoLoader
    extends AbstractConnectionInfoLoader<CustomDataSource, DataSourceConnectionConfig> {

    public CustomDataSourceConnectionInfoLoader(
            ConnectionInfoProperties properties,
            List<ConnectionInfoReader<DataSourceConnectionConfig>> readers) {
        super(properties, readers);
    }

    @Override
    public String getLoaderKey() {
        return "customdatasource";
    }

    @Override
    protected ConnectionInfo<CustomDataSource> createConnectionInfo(
            DataSourceConnectionConfig connectionConfig) {
        CustomDataSource dataSource = new CustomDataSource();
        // 설정...
        return new ConnectionInfo<>(
            new ConnectionInfoKey(getLoaderKey(), connectionConfig.getConnection()), dataSource);
    }
}
```

## 모니터링 및 관리

### DevCheck 통합

`bluesky-boot.dev-check.enabled=true`이면 registry에 올라간 connection 목록을 볼 수 있습니다:

```
GET /blueskyBoot/connectionInfo/connectionInfoKeyList
```

### 로깅

연결 정보 로드 과정은 DEBUG 레벨로 로깅됩니다:

```properties
logging.level.io.github.luversof.boot.connectioninfo.jdbc=DEBUG
```

## 예외 처리

### 일반적인 문제와 해결방법

1. **연결 정보를 찾을 수 없음** (`<alias>DataSource` 빈이 없거나 `ConnectionInfoUtil.getConnection`이 `null`)
   - DEBUG 로그에 `cannot find database connection (connection-name)`이 남습니다
   - 데이터베이스에 해당 connection 데이터가 있는지 확인
   - 설정된 연결 이름이 정확한지 확인

2. **reader 설정 누락**
   ```
   bluesky-boot.connection-info.readers.<reader>.properties is not configured
   ```
   - reader를 켰지만(`enabled=true`) 메타 DB의 url · username · password를 설정하지 않았습니다

3. **데이터베이스 연결 실패**
   - Reader용 데이터베이스 연결 정보 확인
   - 네트워크 연결 상태 확인
   - 자격증명 복호화 확인

4. **Driver 클래스를 찾을 수 없음**
   - 필요한 JDBC Driver 의존성이 추가되어 있는지 확인
   - 클래스패스에 올바른 Driver가 포함되어 있는지 확인

## 요구사항

- Java 25+
- Spring Boot 4.x
- 지원 데이터베이스의 JDBC Driver
- bluesky-boot-connectioninfo 모듈
- bluesky-boot-crypto 모듈 (암호화 기능 사용시)

## 라이센스

이 프로젝트는 Apache License 2.0 하에 배포됩니다.