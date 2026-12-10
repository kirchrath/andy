package de.kirchrath.andy.analysis.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import de.kirchrath.andy.analysis.data.entity.AiProviderType;

class LocalBaseUrlPolicyTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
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
        });
    }

    @Test
    void thatTheServerEditionShouldResultIntoTheServerPolicy() {
        // given / when / then
        runner.run(context -> assertThat(context).hasSingleBean(BaseUrlPolicy.class)
                .hasSingleBean(ServerBaseUrlPolicy.class));
    }
}
