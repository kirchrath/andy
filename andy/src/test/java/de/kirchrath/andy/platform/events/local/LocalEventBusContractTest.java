package de.kirchrath.andy.platform.events.local;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.JdbcClientAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.JdbcTemplateAutoConfiguration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import de.kirchrath.andy.platform.config.AndyPlatformAutoConfiguration;
import de.kirchrath.andy.platform.events.ContractHandlers;
import de.kirchrath.andy.platform.events.EventBusContract;
import de.kirchrath.andy.platform.api.EventPublisher;

import static org.assertj.core.api.Assertions.assertThat;

/** The local edition: the log in the database. It must do what the server edition does (see EventBusContract). */
@Testcontainers
@SpringJUnitConfig(LocalEventBusContractTest.Config.class)
@TestPropertySource(properties = "andy.mode=local")
class LocalEventBusContractTest extends EventBusContract {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(DockerImageName.parse("postgres:18.7"));

    @TestConfiguration(proxyBeanMethods = false)
    @ImportAutoConfiguration({
        DataSourceAutoConfiguration.class,
        DataSourceTransactionManagerAutoConfiguration.class,
        JdbcTemplateAutoConfiguration.class,
        JdbcClientAutoConfiguration.class,
        JacksonAutoConfiguration.class,
        AndyPlatformAutoConfiguration.class,
        LocalEventBusAutoConfiguration.class
    })
    static class Config {

        @Bean
        ContractHandlers contractHandlers() {
            return new ContractHandlers();
        }
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private EventPublisher publisher;

    @Autowired
    private ContractHandlers handlers;

    @Override
    protected EventPublisher publisher() {
        return publisher;
    }

    @Override
    protected ContractHandlers handlers() {
        return handlers;
    }

    @Test
    void thatTheLocalEditionShouldResultIntoTheLocalEventPublisher() {
        assertThat(publisher).isInstanceOf(LocalEventPublisher.class);
    }
}
