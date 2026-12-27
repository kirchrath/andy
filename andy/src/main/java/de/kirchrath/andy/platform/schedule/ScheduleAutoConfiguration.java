package de.kirchrath.andy.platform.schedule;

import javax.sql.DataSource;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.config.AndyPlatformAutoConfiguration;

/** Server edition: lets several instances run at the same time without repeating the schedules. */
@AutoConfiguration(after = AndyPlatformAutoConfiguration.class,
        afterName = "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration")
@ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "server", matchIfMissing = true)
@ConditionalOnBean(DataSource.class)
public class ScheduleAutoConfiguration {

    @Bean
    Leadership leadership(DataSource dataSource, TenantContext context) {
        return new Leadership(dataSource, context);
    }

    /** Static: it is needed before the beans it wraps. */
    @Bean
    static LeaderSchedulePostProcessor leaderSchedulePostProcessor(ObjectProvider<Leadership> leadership) {
        return new LeaderSchedulePostProcessor(leadership);
    }
}
