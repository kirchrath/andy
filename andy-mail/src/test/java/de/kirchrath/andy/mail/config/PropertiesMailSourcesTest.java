package de.kirchrath.andy.mail.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.mail.data.entity.LifeArea;

class PropertiesMailSourcesTest {

    @Test
    void thatTheSourcesShouldBeTheOnesOfTheProperties() {
        // given
        var account = new MailProperties.Account("me@example.org", "secret", null, null, null, LifeArea.PERSONAL);
        var directory = new MailProperties.Directory(Path.of("/inbox"), LifeArea.WORK, null);
        var defaults = new MailProperties.Server("imap.example.org", 993, "INBOX");
        var properties = new MailProperties(
                Duration.ofMinutes(1), 100, Map.of(), defaults, Map.of("private", account), Map.of("outlook", directory));

        // when
        var sources = new PropertiesMailSources(properties);

        // then
        assertThat(sources.accounts()).containsEntry("private", account);
        assertThat(sources.directories()).containsEntry("outlook", directory);
        assertThat(sources.defaults()).isEqualTo(defaults);
    }
}
