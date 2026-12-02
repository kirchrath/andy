package de.kirchrath.andy.ask.services;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.List;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.ask.dto.AskEventDto;
import de.kirchrath.andy.ask.dto.AskToolSet;
import de.kirchrath.andy.ask.dto.AskMessageDto;
import de.kirchrath.andy.ask.dto.AskRoleDto;
import de.kirchrath.andy.ask.dto.LifeAreaDto;

class AskApplicationServiceTest {

    private final AskDomainService domainService = mock(AskDomainService.class);
    private final AskApplicationService applicationService = new AskApplicationService(domainService);

    @Test
    void givenAQuestion_whenAsking_thenTheDomainServiceAnswersIt() {
        // given
        var messages = List.of(new AskMessageDto(AskRoleDto.USER, "Hi"));
        var tools = mock(AskToolSet.class);
        Consumer<AskEventDto> sink = event -> { };

        // when
        applicationService.ask(LifeAreaDto.WORK, messages, tools, sink);

        // then
        verify(domainService).ask(LifeAreaDto.WORK, messages, tools, sink);
    }
}
