package de.kirchrath.andy.platform.security;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.web.SecurityFilterChain;

import static org.assertj.core.api.Assertions.assertThat;

class AndySecurityAutoConfigurationTest {

    private final ApplicationContextRunner runner =
            new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(AndySecurityAutoConfiguration.class));

    @Test
    void givenNoWebApplication_whenStarting_thenNothingIsConfigured() {
        runner.run(context -> assertThat(context).doesNotHaveBean(SecurityFilterChain.class));
    }

    @Test
    void givenNoLocalToken_whenStartingLocally_thenOneIsMadeUp() {
        new org.springframework.boot.test.context.runner.WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        AndySecurityAutoConfiguration.class,
                        org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration.class,
                        org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration.class))
                .withPropertyValues("andy.mode=local")
                .run(context -> assertThat(context.getBean(LocalToken.class).value()).hasSizeGreaterThan(20));
    }

    @Test
    void givenBlankLocalToken_whenStartingLocally_thenOneIsMadeUp() {
        new org.springframework.boot.test.context.runner.WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        AndySecurityAutoConfiguration.class,
                        org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration.class,
                        org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration.class))
                .withPropertyValues("andy.mode=local", "andy.security.local-token= ")
                .run(context -> assertThat(context.getBean(LocalToken.class).value()).isNotBlank());
    }
}
