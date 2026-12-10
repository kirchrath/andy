package de.kirchrath.andy.platform.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class AndyPlatformAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AndyPlatformAutoConfiguration.class));

    @Test
    void thatNoSettingShouldResultIntoTheServerMode() {
        runner.run(context -> assertThat(context.getBean(AndyProperties.class).mode()).isEqualTo(AndyMode.SERVER));
    }

    @Test
    void thatTheLocalModeShouldResultIntoTheLocalMode() {
        runner.withPropertyValues("andy.mode=local")
                .run(context -> assertThat(context.getBean(AndyProperties.class).mode()).isEqualTo(AndyMode.LOCAL));
    }

    @Test
    void thatAnUnknownModeShouldResultIntoAFailedStart() {
        runner.withPropertyValues("andy.mode=cloud").run(context -> assertThat(context).hasFailed());
    }
}
