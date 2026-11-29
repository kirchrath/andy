package de.kirchrath.andy.kafka.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.context.annotation.Configuration;

import de.kirchrath.andy.kafka.data.entity.LifeArea;

class SourcePropertiesTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withUserConfiguration(SourcePropertiesConfiguration.class);

    @Test
    void thatAClusterShouldResultIntoItsSettingsAndTheDefaultTopicPattern() {
        // when
        contextRunner.withPropertyValues(
                "app.sources.clusters.partner.bootstrap-servers=kafka.partner.test:9092",
                "app.sources.clusters.partner.area=WORK",
                "app.sources.clusters.partner.properties.security.protocol=SASL_SSL").run(context -> {
            // then
            assertThat(context).hasNotFailed();
            var cluster = context.getBean(SourceProperties.class).clusters().get("partner");
            assertThat(cluster.bootstrapServers()).isEqualTo("kafka.partner.test:9092");
            assertThat(cluster.area()).isEqualTo(LifeArea.WORK);
            assertThat(cluster.topicPattern()).isEqualTo(SourceProperties.DEFAULT_TOPIC_PATTERN);
            assertThat(cluster.properties()).containsEntry("security.protocol", "SASL_SSL");
        });
    }

    @Test
    void thatAnOwnTopicPatternShouldResultIntoThisPattern() {
        // when
        contextRunner.withPropertyValues(
                "app.sources.clusters.partner.bootstrap-servers=kafka.partner.test:9092",
                "app.sources.clusters.partner.area=PERSONAL",
                "app.sources.clusters.partner.topic-pattern=errors-.*").run(context -> {
            // then
            assertThat(context.getBean(SourceProperties.class).clusters().get("partner").topicPattern())
                    .isEqualTo("errors-.*");
        });
    }

    @Test
    void thatAClusterWithoutAnAreaShouldResultIntoAFailedStart() {
        // when
        contextRunner.withPropertyValues("app.sources.clusters.partner.bootstrap-servers=kafka.partner.test:9092")
                .run(context -> {
                    // then
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).rootCause()
                            .hasMessageContaining("clusters[partner].area");
                });
    }

    @Test
    void thatNoClustersShouldResultIntoAnEmptyMap() {
        // when
        contextRunner.run(context -> {
            // then
            assertThat(context.getBean(SourceProperties.class).clusters()).isEmpty();
        });
    }

    @Configuration
    @EnableConfigurationProperties(SourceProperties.class)
    static class SourcePropertiesConfiguration {
    }
}
