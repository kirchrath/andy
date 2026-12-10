package de.kirchrath.andy.analysis.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import de.kirchrath.andy.analysis.data.entity.AiProviderType;
import de.kirchrath.andy.analysis.exception.InvalidBaseUrlException;

class PermissiveBaseUrlPolicyTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withBean(ServerBaseUrlPolicy.class)
            .withBean(PermissiveBaseUrlPolicy.class);

    @Test
    void thatTheFlagShouldResultIntoEveryAddressBeingFine() {
        // given / when / then
        runner.withPropertyValues("app.allow-private-hosts=true").run(context ->
                assertThatCode(() -> context.getBean(BaseUrlPolicy.class).check(AiProviderType.OLLAMA, "http://ai-stub:8000"))
                        .doesNotThrowAnyException());
    }

    @Test
    void thatNoFlagShouldResultIntoTheServerPolicy() {
        // given / when / then
        runner.run(context -> {
            assertThat(context).doesNotHaveBean(PermissiveBaseUrlPolicy.class);
            assertThatThrownBy(() -> context.getBean(BaseUrlPolicy.class).check(AiProviderType.OLLAMA, "http://ai-stub:8000"))
                    .isInstanceOf(InvalidBaseUrlException.class);
        });
    }
}
