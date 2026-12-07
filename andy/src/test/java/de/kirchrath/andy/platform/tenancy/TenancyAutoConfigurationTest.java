package de.kirchrath.andy.platform.tenancy;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;

import de.kirchrath.andy.platform.api.ActiveTenants;
import de.kirchrath.andy.platform.api.TenantAvailability;
import de.kirchrath.andy.platform.api.TenantMemberships;
import de.kirchrath.andy.platform.config.AndyPlatformAutoConfiguration;

class TenancyAutoConfigurationTest {

    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AndyPlatformAutoConfiguration.class, TenancyAutoConfiguration.class));

    @Test
    void thatTheServerModeShouldResultIntoTheMembershipsOfTheToken() {
        runner.withBean(ActiveTenants.class, () -> tenantId -> TenantAvailability.ACTIVE)
                .run(context -> assertThat(context.getBean(TenantMemberships.class))
                        .isInstanceOf(JwtTenantMemberships.class));
    }

    @Test
    void thatTheLocalModeShouldResultIntoTheOneUserAsOwner() {
        runner.withBean(ActiveTenants.class, () -> tenantId -> TenantAvailability.ACTIVE)
                .withPropertyValues("andy.mode=local")
                .run(context -> assertThat(context.getBean(TenantMemberships.class))
                        .isInstanceOf(LocalTenantMemberships.class));
    }

    @Test
    void thatNoTenantRegisterShouldResultIntoNoTenantFilter() {
        runner.run(context -> assertThat(context).doesNotHaveBean(TenantMemberships.class));
    }
}
