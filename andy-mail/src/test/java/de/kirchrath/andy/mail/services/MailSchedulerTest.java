package de.kirchrath.andy.mail.services;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

class MailSchedulerTest {

    @Test
    void thatPollingShouldResultIntoOnePollPerAccountAndDirectory() {
        // given
        var applicationService = mock(MailApplicationService.class);
        when(applicationService.findAccountNames()).thenReturn(List.of("private", "work"));
        when(applicationService.findDirectoryNames()).thenReturn(List.of("outlook"));
        var scheduler = new MailScheduler(applicationService);

        // when
        scheduler.pollAccounts();

        // then
        verify(applicationService).poll("private");
        verify(applicationService).poll("work");
        verify(applicationService).pollDirectory("outlook");
    }
}
