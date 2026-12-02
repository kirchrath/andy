package de.kirchrath.andy.ask.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.ask.dto.ElementKindDto;
import de.kirchrath.andy.ask.dto.ElementSearchDto;
import de.kirchrath.andy.ask.dto.ElementSearchResultDto;
import de.kirchrath.andy.ask.dto.LifeAreaDto;

class AskQueryApplicationServiceTest {

    private final AskQueryDomainService domainService = mock(AskQueryDomainService.class);
    private final AskQueryApplicationService applicationService = new AskQueryApplicationService(domainService);

    @Test
    void givenLookups_whenCalling_thenTheyAreDelegatedToTheDomainService() {
        // given
        var search = new ElementSearchDto(null, null, null, null, false, null, null, null, null);
        var result = new ElementSearchResultDto(0, false, List.of());
        var id = UUID.randomUUID();
        when(domainService.search(LifeAreaDto.WORK, search)).thenReturn(result);
        when(domainService.count(LifeAreaDto.WORK, search)).thenReturn(Map.of(ElementKindDto.TASK, 1L));
        when(domainService.get(LifeAreaDto.WORK, id)).thenReturn(Optional.empty());
        when(domainService.tags(LifeAreaDto.WORK)).thenReturn(List.of("a"));

        // when / then
        assertThat(applicationService.search(LifeAreaDto.WORK, search)).isSameAs(result);
        assertThat(applicationService.count(LifeAreaDto.WORK, search)).containsEntry(ElementKindDto.TASK, 1L);
        assertThat(applicationService.get(LifeAreaDto.WORK, id)).isEmpty();
        assertThat(applicationService.tags(LifeAreaDto.WORK)).containsExactly("a");
    }
}
