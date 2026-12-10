package de.kirchrath.andy.platform.tenancy;

import javax.sql.DataSource;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;

import de.kirchrath.andy.platform.api.TenantContext;

/** Wraps every data source so that each connection works in the schema of the current tenant context. */
public class TenantSchemaDataSourcePostProcessor implements BeanPostProcessor {

    private final ObjectProvider<TenantContext> context;

    public TenantSchemaDataSourcePostProcessor(ObjectProvider<TenantContext> context) {
        this.context = context;
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        if (bean instanceof DataSource dataSource && !(bean instanceof TenantSchemaDataSource)) {
            return new TenantSchemaDataSource(dataSource, context.getObject());
        }
        return bean;
    }
}
