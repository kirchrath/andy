package de.kirchrath.andy.mail.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.context.annotation.Configuration;

import de.kirchrath.andy.mail.data.entity.LifeArea;

class MailPropertiesTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withUserConfiguration(MailPropertiesConfiguration.class)
            .withPropertyValues("app.mail.accounts.private.username=me@andy.test", "app.mail.accounts.private.password=x");

    @Test
    void thatAnAccountWithAnAreaShouldResultIntoTheBoundArea() {
        // when
        contextRunner.withPropertyValues("app.mail.accounts.private.area=PERSONAL").run(context -> {
            // then
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(MailProperties.class).accounts().get("private").area())
                    .isEqualTo(LifeArea.PERSONAL);
        });
    }

    @Test
    void thatAnAccountWithoutAnAreaShouldResultIntoAFailedStart() {
        // when
        contextRunner.run(context -> {
            // then
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).rootCause().hasMessageContaining("accounts[private].area");
        });
    }

    @Test
    void thatADirectoryShouldResultIntoItsPathAreaAndDefaultStableTime() {
        // when
        contextRunner.withPropertyValues(
                "app.mail.accounts.private.area=PERSONAL",
                "app.mail.directories.outlook.path=/inbox/outlook",
                "app.mail.directories.outlook.area=WORK").run(context -> {
            // then
            var directory = context.getBean(MailProperties.class).directories().get("outlook");
            assertThat(directory.path()).hasToString("/inbox/outlook");
            assertThat(directory.area()).isEqualTo(LifeArea.WORK);
            assertThat(directory.stableAfter()).isEqualTo(Duration.ofSeconds(5));
        });
    }

    @Test
    void thatADirectoryWithoutAnAreaShouldResultIntoAFailedStart() {
        // when
        contextRunner.withPropertyValues(
                "app.mail.accounts.private.area=PERSONAL",
                "app.mail.directories.outlook.path=/inbox/outlook").run(context -> {
            // then
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).rootCause().hasMessageContaining("directories[outlook].area");
        });
    }

    @Test
    void thatADirectoryWithTheNameOfAnAccountShouldResultIntoAFailedStart() {
        // when
        contextRunner.withPropertyValues(
                "app.mail.accounts.private.area=PERSONAL",
                "app.mail.directories.private.path=/inbox/outlook",
                "app.mail.directories.private.area=WORK").run(context -> {
            // then
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).rootCause().hasMessageContaining("account and a directory");
        });
    }

    @Configuration
    @EnableConfigurationProperties(MailProperties.class)
    static class MailPropertiesConfiguration {
    }
}
