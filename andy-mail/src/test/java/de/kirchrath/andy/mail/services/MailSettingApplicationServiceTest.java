package de.kirchrath.andy.mail.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.mail.dto.LifeAreaDto;
import de.kirchrath.andy.mail.dto.MailAccountSettingDataDto;
import de.kirchrath.andy.mail.dto.MailDirectorySettingDataDto;
import de.kirchrath.andy.mail.dto.MailSettingListDto;
import de.kirchrath.andy.mail.dto.MailTestResultDto;

class MailSettingApplicationServiceTest {

    private final MailSettingDomainService domainService = mock(MailSettingDomainService.class);
    private final MailSettingApplicationService service = new MailSettingApplicationService(domainService);

    @Test
    void thatEveryUseCaseShouldBeHandedOverToTheDomainService() {
        // given
        var list = new MailSettingListDto(List.of(), List.of());
        var result = new MailTestResultDto(true, "");
        var account = new MailAccountSettingDataDto("u", "h", 1, "f", LifeAreaDto.WORK);
        var directory = new MailDirectorySettingDataDto("/p", LifeAreaDto.WORK);
        when(domainService.findMailSettings()).thenReturn(list);
        when(domainService.testAccount("a")).thenReturn(result);

        // when / then
        assertThat(service.findMailSettings()).isSameAs(list);
        assertThat(service.testAccount("a")).isSameAs(result);
        service.saveAccount("a", account);
        service.deleteAccount("a");
        service.saveDirectory("d", directory);
        service.deleteDirectory("d");
        verify(domainService).saveAccount("a", account);
        verify(domainService).deleteAccount("a");
        verify(domainService).saveDirectory("d", directory);
        verify(domainService).deleteDirectory("d");
    }
}
