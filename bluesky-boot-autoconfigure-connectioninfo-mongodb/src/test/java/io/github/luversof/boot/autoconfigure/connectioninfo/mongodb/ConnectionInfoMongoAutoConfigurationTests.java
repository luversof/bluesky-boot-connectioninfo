package io.github.luversof.boot.autoconfigure.connectioninfo.mongodb;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import com.mongodb.client.MongoClient;

import io.github.luversof.boot.autoconfigure.connectioninfo.ConnectionInfoAutoConfiguration;
import io.github.luversof.boot.connectioninfo.ConnectionInfoReader;
import io.github.luversof.boot.connectioninfo.ConnectionInfoRegistry;
import io.github.luversof.boot.connectioninfo.ConnectionInfoUtil;

/** 실제 MongoDB 없이 도는 시험. */
class ConnectionInfoMongoAutoConfigurationTests {

  private static final String PREFIX = "bluesky-boot.connection-info.";

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withConfiguration(
              AutoConfigurations.of(
                  ConnectionInfoAutoConfiguration.class,
                  ConnectionInfoMongoAutoConfiguration.class));

  /** 설정 이름이 틀리면 reader가 조용히 빠지므로 켰을 때 그 reader만 등록되는지 본다. */
  @ParameterizedTest
  @ValueSource(strings = {"mongodb-mongoclient", "properties-mongoclient"})
  void registersOnlyEnabledReader(String readerKey) {
    this.contextRunner.run(
        context -> assertThat(context).doesNotHaveBean(ConnectionInfoReader.class));
    this.contextRunner
        .withPropertyValues(PREFIX + "readers." + readerKey + ".enabled=true")
        .run(context ->
            assertThat(context.getBean(ConnectionInfoReader.class).getReaderKey())
                .isEqualTo(readerKey));
  }

  @Test
  void createsMongoClientFromProperties() {
    this.contextRunner
        .withInitializer(ConnectionInfoUtil::setApplicationContext)
        .withPropertyValues(
            PREFIX + "readers.properties-mongoclient.enabled=true",
            PREFIX + "loaders.mongoclient.enabled=true",
            PREFIX + "loaders.mongoclient.connections.app=mongo1",
            PREFIX + "mongodb.connection-map.mongo1.hosts=localhost:1",
            PREFIX + "mongodb.connection-map.mongo1.database=test")
        .run(context -> {
          assertThat(context.getBean(ConnectionInfoRegistry.class).getConnectionInfoList())
              .hasSize(1);
          assertThat(ConnectionInfoUtil.getConnection("app", MongoClient.class)).isNotNull();
        });
  }
}
