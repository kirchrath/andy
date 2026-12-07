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
}
