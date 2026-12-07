package de.kirchrath.andy.platform.events.local;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.JdbcClientAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.JdbcTemplateAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.config.AndyPlatformAutoConfiguration;

@Testcontainers
class LocalEventBusAutoConfigurationTest {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(DockerImageName.parse("postgres:18.7"));

    private ApplicationContextRunner runner(String... extra) {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        DataSourceAutoConfiguration.class,
                        DataSourceTransactionManagerAutoConfiguration.class,
                        JdbcTemplateAutoConfiguration.class,
                        JdbcClientAutoConfiguration.class,
                        JacksonAutoConfiguration.class,
                        AndyPlatformAutoConfiguration.class,
                        LocalEventBusAutoConfiguration.class))
                .withPropertyValues(extra);
    }

    private String[] database(String... more) {
        var properties = new java.util.ArrayList<>(java.util.List.of(
                "spring.datasource.url=" + POSTGRES.getJdbcUrl(),
                "spring.datasource.username=" + POSTGRES.getUsername(),
                "spring.datasource.password=" + POSTGRES.getPassword()));
        properties.addAll(java.util.List.of(more));
        return properties.toArray(String[]::new);
    }

    @Test
    void thatTheLocalModeWithADatabaseShouldResultIntoTheLocalEventBus() {
        runner(database("andy.mode=local")).run(context -> {
            assertThat(context.getBean(EventPublisher.class)).isInstanceOf(LocalEventPublisher.class);
            assertThat(context).hasSingleBean(LocalEventLog.class).hasSingleBean(LocalEventDispatcher.class);
            assertThat(context.getBean(LocalEventBusProperties.class).retries()).isEqualTo(10);
            assertThat(context.getBean(LocalEventBusProperties.class).retryDelay()).hasSeconds(10);
            assertThat(context.getBean(LocalEventBusProperties.class).pollInterval()).hasSeconds(1);
        });
    }

    @Test
    void thatTheSettingsShouldBeChangeable() {
        runner(database("andy.mode=local", "andy.events.retries=3", "andy.events.retry-delay=2s",
                "andy.events.poll-interval=500ms")).run(context -> {
            var properties = context.getBean(LocalEventBusProperties.class);
            assertThat(properties.retries()).isEqualTo(3);
            assertThat(properties.retryDelay()).hasSeconds(2);
            assertThat(properties.pollInterval()).hasMillis(500);
        });
    }

    @Test
    void thatTheServerModeShouldResultIntoNoLocalEventBus() {
        runner(database()).run(context -> assertThat(context).doesNotHaveBean(LocalEventLog.class));
    }

    @Test
    void thatTheLocalModeWithoutADatabaseShouldResultIntoNoLocalEventBus() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(JacksonAutoConfiguration.class, LocalEventBusAutoConfiguration.class))
                .withPropertyValues("andy.mode=local")
                .run(context -> assertThat(context).doesNotHaveBean(LocalEventLog.class));
    }
}
