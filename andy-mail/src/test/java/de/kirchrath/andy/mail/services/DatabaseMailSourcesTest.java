package de.kirchrath.andy.mail.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.mail.config.MailProperties;
import de.kirchrath.andy.mail.data.entity.LifeArea;
import de.kirchrath.andy.mail.data.entity.MailAccountSetting;
import de.kirchrath.andy.mail.data.entity.MailDirectorySetting;
import de.kirchrath.andy.mail.data.repository.MailAccountSettingRepository;
import de.kirchrath.andy.mail.data.repository.MailDirectorySettingRepository;

class DatabaseMailSourcesTest {

    private final MailAccountSettingRepository accounts = mock(MailAccountSettingRepository.class);
    private final MailDirectorySettingRepository directories = mock(MailDirectorySettingRepository.class);
    private final MailSecrets secrets = mock(MailSecrets.class);
    private final DatabaseMailSources sources = new DatabaseMailSources(accounts, directories, secrets);

    @Test
    void thatAccountsShouldGetTheirPasswordFromTheSecretsAndNullWithoutOne() {
        // given
        when(accounts.findAllByOrderByNameAsc()).thenReturn(List.of(
                MailAccountSetting.builder().name("a").username("ua").host("h").port(993).folder("INBOX").area(LifeArea.WORK).build(),
                MailAccountSetting.builder().name("b").username("ub").host("h").port(993).folder("INBOX").area(LifeArea.PERSONAL).build()));
        when(secrets.password("a")).thenReturn(Optional.of("pw"));
        when(secrets.password("b")).thenReturn(Optional.empty());

        // when
        var result = sources.accounts();

        // then
        assertThat(result.keySet()).containsExactly("a", "b");
        assertThat(result.get("a")).isEqualTo(new MailProperties.Account("ua", "pw", "h", 993, "INBOX", LifeArea.WORK));
        assertThat(result.get("b").password()).isNull();
    }

    @Test
    void thatDirectoriesShouldKeepTheirOrderAndGetTheDefaultStableTime() {
        // given
        when(directories.findAllByOrderByNameAsc()).thenReturn(List.of(
                MailDirectorySetting.builder().name("x").path("/x").area(LifeArea.WORK).build(),
                MailDirectorySetting.builder().name("y").path("/y").area(LifeArea.PERSONAL).build()));

        // when
        var result = sources.directories();

        // then
        assertThat(result.keySet()).containsExactly("x", "y");
        assertThat(result.get("x").path()).isEqualTo(Path.of("/x"));
        assertThat(result.get("x").stableAfter()).isNotNull();
    }

    @Test
    void thatNoServerDefaultsShouldExist() {
        // when / then
        assertThat(sources.defaults()).isEqualTo(new MailProperties.Server(null, null, null));
    }
}
