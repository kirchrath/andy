package de.kirchrath.andy.mail.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import de.kirchrath.andy.mail.converter.MailSettingConverter;
import de.kirchrath.andy.mail.converter.MailSettingMapperImpl;
import de.kirchrath.andy.mail.data.entity.LifeArea;
import de.kirchrath.andy.mail.data.entity.MailAccountSetting;
import de.kirchrath.andy.mail.data.entity.MailDirectorySetting;
import de.kirchrath.andy.mail.data.repository.MailAccountSettingRepository;
import de.kirchrath.andy.mail.data.repository.MailDirectorySettingRepository;
import de.kirchrath.andy.mail.dto.LifeAreaDto;
import de.kirchrath.andy.mail.dto.MailAccountSettingDataDto;
import de.kirchrath.andy.mail.dto.MailDirectorySettingDataDto;
import de.kirchrath.andy.mail.exception.MailFetchException;
import de.kirchrath.andy.mail.exception.MailSettingConflictException;
import de.kirchrath.andy.mail.exception.MailSettingNotFoundException;
import de.kirchrath.andy.mail.outbound.ImapAccount;
import de.kirchrath.andy.mail.outbound.ImapMailClient;

class MailSettingDomainServiceTest {

    private final MailAccountSettingRepository accounts = mock(MailAccountSettingRepository.class);
    private final MailDirectorySettingRepository directories = mock(MailDirectorySettingRepository.class);
    private final MailSecrets secrets = mock(MailSecrets.class);
    private final ImapMailClient imapMailClient = mock(ImapMailClient.class);
    private final MailSettingDomainService service = new MailSettingDomainService(
            accounts, directories, new MailSettingConverter(new MailSettingMapperImpl()), secrets, imapMailClient);

    private static final MailAccountSettingDataDto ACCOUNT =
            new MailAccountSettingDataDto("me@x", "imap.x", 993, "INBOX", LifeAreaDto.WORK);

    private MailAccountSetting stored() {
        return MailAccountSetting.builder().id(java.util.UUID.randomUUID()).name("work").username("old").host("old")
                .port(1).folder("old").area(LifeArea.PERSONAL).version(2L).build();
    }

    @Test
    void thatTheListShouldHoldAccountsWithPasswordFlagAndDirectories() {
        // given
        when(accounts.findAllByOrderByNameAsc()).thenReturn(List.of(stored()));
        when(secrets.password("work")).thenReturn(Optional.of("pw"));
        when(directories.findAllByOrderByNameAsc()).thenReturn(List.of(
                MailDirectorySetting.builder().name("o").path("/o").area(LifeArea.WORK).build()));

        // when
        var list = service.findMailSettings();

        // then
        assertThat(list.accounts()).singleElement().satisfies(item -> assertThat(item.passwordSet()).isTrue());
        assertThat(list.directories()).singleElement().satisfies(item -> assertThat(item.name()).isEqualTo("o"));
    }

    @Test
    void thatANewAccountShouldBeSaved() {
        // given
        when(directories.existsByName("work")).thenReturn(false);
        when(accounts.findByName("work")).thenReturn(Optional.empty());

        // when
        service.saveAccount("work", ACCOUNT);

        // then
        var saved = ArgumentCaptor.forClass(MailAccountSetting.class);
        verify(accounts).save(saved.capture());
        assertThat(saved.getValue().host()).isEqualTo("imap.x");
    }

    @Test
    void thatAnExistingAccountShouldBeChangedAndKeepItsIdentity() {
        // given
        var existing = stored();
        when(accounts.findByName("work")).thenReturn(Optional.of(existing));

        // when
        service.saveAccount("work", ACCOUNT);

        // then
        var saved = ArgumentCaptor.forClass(MailAccountSetting.class);
        verify(accounts).save(saved.capture());
        assertThat(saved.getValue().id()).isEqualTo(existing.id());
        assertThat(saved.getValue().version()).isEqualTo(2L);
        assertThat(saved.getValue().username()).isEqualTo("me@x");
        assertThat(saved.getValue().area()).isEqualTo(LifeArea.WORK);
    }

    @Test
    void thatAnAccountWithTheNameOfADirectoryShouldBeRefused() {
        // given
        when(directories.existsByName("work")).thenReturn(true);

        // when / then
        assertThatThrownBy(() -> service.saveAccount("work", ACCOUNT)).isInstanceOf(MailSettingConflictException.class);
        verify(accounts, never()).save(any());
    }

    @Test
    void thatADirectoryShouldBeSavedChangedAndRefusedWithTheNameOfAnAccount() {
        // given
        var data = new MailDirectorySettingDataDto("/in", LifeAreaDto.WORK);
        var existing = MailDirectorySetting.builder().id(java.util.UUID.randomUUID()).name("o").path("/old")
                .area(LifeArea.PERSONAL).build();
        when(directories.findByName("o")).thenReturn(Optional.of(existing));
        when(directories.findByName("new")).thenReturn(Optional.empty());
        when(accounts.existsByName("taken")).thenReturn(true);

        // when
        service.saveDirectory("o", data);
        service.saveDirectory("new", data);

        // then
        var saved = ArgumentCaptor.forClass(MailDirectorySetting.class);
        verify(directories, org.mockito.Mockito.times(2)).save(saved.capture());
        assertThat(saved.getAllValues().get(0).id()).isEqualTo(existing.id());
        assertThat(saved.getAllValues().get(0).path()).isEqualTo("/in");
        assertThat(saved.getAllValues().get(1).name()).isEqualTo("new");
        assertThatThrownBy(() -> service.saveDirectory("taken", data)).isInstanceOf(MailSettingConflictException.class);
    }

    @Test
    void thatDeletingShouldRemoveTheSettingAndAnUnknownNameShouldBeNotFound() {
        // given
        var account = stored();
        var directory = MailDirectorySetting.builder().name("o").build();
        when(accounts.findByName("work")).thenReturn(Optional.of(account));
        when(directories.findByName("o")).thenReturn(Optional.of(directory));
        when(accounts.findByName("nope")).thenReturn(Optional.empty());
        when(directories.findByName("nope")).thenReturn(Optional.empty());

        // when
        service.deleteAccount("work");
        service.deleteDirectory("o");

        // then
        verify(accounts).delete(account);
        verify(directories).delete(directory);
        assertThatThrownBy(() -> service.deleteAccount("nope")).isInstanceOf(MailSettingNotFoundException.class);
        assertThatThrownBy(() -> service.deleteDirectory("nope")).isInstanceOf(MailSettingNotFoundException.class);
    }

    @Test
    void thatTheTestOfAnAccountShouldBeGoodBadWithTheReasonOrWithoutPassword() {
        // given
        when(accounts.findByName("work")).thenReturn(Optional.of(stored()));
        when(accounts.findByName("nope")).thenReturn(Optional.empty());
        when(secrets.password("work")).thenReturn(Optional.empty(), Optional.of("pw"), Optional.of("pw"));
        doThrow(new MailFetchException("failed", new IllegalStateException("bad password")))
                .when(imapMailClient).check(any(ImapAccount.class));

        // when
        var withoutPassword = service.testAccount("work");
        var failing = service.testAccount("work");
        org.mockito.Mockito.doNothing().when(imapMailClient).check(any(ImapAccount.class));
        var good = service.testAccount("work");

        // then
        assertThat(withoutPassword.ok()).isFalse();
        assertThat(failing.ok()).isFalse();
        assertThat(failing.message()).contains("bad password");
        assertThat(good.ok()).isTrue();
        assertThatThrownBy(() -> service.testAccount("nope")).isInstanceOf(MailSettingNotFoundException.class);
    }
}
