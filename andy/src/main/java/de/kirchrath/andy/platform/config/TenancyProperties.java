package de.kirchrath.andy.platform.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param globalSchema the schema of the tenant register ({@code andy.tenancy.global-schema})
 * @param claim        the claim of the token with the memberships {@code [{id, role}]} ({@code andy.tenancy.claim})
 * @param header       the header of an event with its tenant ({@code andy.tenancy.header})
 * @param userHeader   the header of an event with the user that caused it ({@code andy.tenancy.user-header})
 */
@ConfigurationProperties("andy.tenancy")
public record TenancyProperties(@DefaultValue("andy") String globalSchema, @DefaultValue("andy_tenants") String claim,
        @DefaultValue("andy-tenant") String header, @DefaultValue("andy-user") String userHeader) {
}
