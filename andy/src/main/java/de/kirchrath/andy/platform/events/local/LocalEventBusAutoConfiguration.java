package de.kirchrath.andy.platform.events.local;

import javax.sql.DataSource;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;

import de.kirchrath.andy.platform.api.CurrentUser;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.events.EventTenant;
import tools.jackson.databind.json.JsonMapper;

/** The event bus of the local edition: the events are rows in the database and handlers are called inside the process. */
@AutoConfiguration(afterName = {
        "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
        "org.springframework.boot.jdbc.autoconfigure.JdbcTemplateAutoConfiguration",
        "org.springframework.boot.jdbc.autoconfigure.JdbcClientAutoConfiguration",
        "org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration",
        "org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration"})
@ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "local")
@ConditionalOnBean(DataSource.class)
@EnableConfigurationProperties(LocalEventBusProperties.class)
public class LocalEventBusAutoConfiguration {

    /** Static: a post processor is created before the other beans. */
    @Bean
    static EventHandlerRegistrar eventHandlerRegistrar(Environment environment) {
        return new EventHandlerRegistrar(environment);
    }

    @Bean
    LocalEventLog localEventLog(
            JdbcClient jdbcClient, PlatformTransactionManager transactionManager, TenantContext tenantContext) {
        var log = new LocalEventLog(jdbcClient, transactionManager, tenantContext);
        log.createTables();
        return log;
    }

    @Bean
    LocalEventDispatcher localEventDispatcher(
            LocalEventLog log,
            JsonMapper jsonMapper,
            EventHandlerRegistrar registrar,
            LocalEventBusProperties properties,
            EventTenant eventTenant,
            CurrentUser currentUser) {
        return new LocalEventDispatcher(log, jsonMapper, registrar::subscriptions, properties, eventTenant, currentUser);
    }

    @Bean
    @ConditionalOnMissingBean(EventPublisher.class)
    EventPublisher localEventPublisher(
            LocalEventLog log, JsonMapper jsonMapper, LocalEventDispatcher dispatcher, TenantContext tenantContext,
            CurrentUser currentUser) {
        return new LocalEventPublisher(log, jsonMapper, dispatcher::wake, tenantContext, currentUser);
    }
}
