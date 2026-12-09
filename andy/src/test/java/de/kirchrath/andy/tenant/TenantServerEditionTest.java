package de.kirchrath.andy.tenant;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import de.kirchrath.andy.tenant.inbound.TenantController;

class TenantServerEditionTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(TenantController.class);

    @Test
    void thatTheLocalEditionShouldResultIntoNoDeletionRequest() {
        // given / when / then
        runner.withPropertyValues("andy.mode=local").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(TenantController.class);
        });
    }

    @Test
    void thatTheServerEditionShouldResultIntoNoLocalTenantManagement() {
        // given / when / then
        new ApplicationContextRunner()
                .withUserConfiguration(de.kirchrath.andy.tenant.inbound.LocalTenantController.class,
                        de.kirchrath.andy.tenant.inbound.LocalStartTenant.class)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(de.kirchrath.andy.tenant.inbound.LocalTenantController.class);
                    assertThat(context).doesNotHaveBean(de.kirchrath.andy.tenant.inbound.LocalStartTenant.class);
                });
    }

    @Test
    void thatTheLocalEditionShouldResultIntoTheLocalTenantManagement() {
        // given / when / then
        new ApplicationContextRunner()
                .withUserConfiguration(de.kirchrath.andy.tenant.inbound.LocalTenantController.class,
                        de.kirchrath.andy.tenant.inbound.LocalStartTenant.class)
                .withBean(de.kirchrath.andy.tenant.services.TenantApplicationService.class,
                        () -> org.mockito.Mockito.mock(de.kirchrath.andy.tenant.services.TenantApplicationService.class))
                .withBean(de.kirchrath.andy.platform.api.TenantContext.class, () -> new de.kirchrath.andy.platform.api.TenantContext("andy"))
                .withPropertyValues("andy.mode=local")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(de.kirchrath.andy.tenant.inbound.LocalTenantController.class);
                    assertThat(context).hasSingleBean(de.kirchrath.andy.tenant.inbound.LocalStartTenant.class);
                });
    }
}
