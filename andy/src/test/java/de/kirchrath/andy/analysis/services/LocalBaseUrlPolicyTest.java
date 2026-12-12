package de.kirchrath.andy.analysis.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import de.kirchrath.andy.analysis.data.entity.AiProviderType;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantLimits;

class LocalBaseUrlPolicyTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withBean(TenantContext.class, () -> new TenantContext("public"))
            .withBean(TenantLimits.class, () -> ServerBaseUrlPolicyTest.limits(false))
            .withUserConfiguration(LocalBaseUrlPolicy.class, ServerBaseUrlPolicy.class);

    @Test
    void thatTheLocalEditionShouldResultIntoEveryAddressBeingFine() {
        // given / when / then
        runner.withPropertyValues("andy.mode=local").run(context -> {
            assertThat(context).hasSingleBean(BaseUrlPolicy.class).hasSingleBean(LocalBaseUrlPolicy.class);
            assertThatCode(() -> context.getBean(BaseUrlPolicy.class).check(AiProviderType.OLLAMA, null))
                    .doesNotThrowAnyException();
            assertThatCode(() -> context.getBean(BaseUrlPolicy.class).check(AiProviderType.OLLAMA, "http://localhost:11434"))
                    .doesNotThrowAnyException();
            assertThat(context.getBean(BaseUrlPolicy.class).ollamaAllowed()).isTrue();
        });
    }

    @Test
    void thatTheServerEditionShouldResultIntoTheServerPolicy() {
        // given / when / then
        runner.run(context -> assertThat(context).hasSingleBean(BaseUrlPolicy.class)
                .hasSingleBean(ServerBaseUrlPolicy.class));
    }
}
