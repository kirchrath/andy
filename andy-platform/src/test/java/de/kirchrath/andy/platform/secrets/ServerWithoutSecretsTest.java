package de.kirchrath.andy.platform.secrets;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;

class ServerWithoutSecretsTest {

    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AndySecretsAutoConfiguration.class));

    @Test
    void givenTheServerEdition_whenStarting_thenThereIsNoSecretStore() {
        runner.run(context -> assertThat(context).doesNotHaveBean(SecretStore.class));
    }

    @Test
    void givenTheLocalEditionWithAStoreOfItsOwn_whenStarting_thenItIsUsed() {
        var own = new SecretStore();
        runner.withPropertyValues("andy.mode=local").withBean(SecretStore.class, () -> own)
                .run(context -> assertThat(context.getBean(SecretStore.class)).isSameAs(own));
    }
}
