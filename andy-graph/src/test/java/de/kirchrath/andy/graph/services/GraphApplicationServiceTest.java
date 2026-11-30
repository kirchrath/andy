package de.kirchrath.andy.graph.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.graph.dto.GraphDto;
import de.kirchrath.andy.graph.dto.LifeAreaDto;
import de.kirchrath.andy.graph.dto.NodeKindDto;

class GraphApplicationServiceTest {

    private final GraphDomainService domainService = mock(GraphDomainService.class);
    private final GraphApplicationService applicationService = new GraphApplicationService(domainService);

    @Test
    void thatReadingTheGraphShouldResultIntoDelegatingToTheDomainService() {
        // given
        var project = UUID.randomUUID();
        var graph = new GraphDto(List.of(), List.of(), false, 0, 0);
        var from = LocalDate.of(2026, 12, 1);
        var to = LocalDate.of(2026, 12, 31);
        when(domainService.graph(List.of(LifeAreaDto.WORK), List.of(NodeKindDto.TASK), project, "tax", from, to, true, 500))
                .thenReturn(graph);

        // when
        var result = applicationService.graph(
                List.of(LifeAreaDto.WORK), List.of(NodeKindDto.TASK), project, "tax", from, to, true, 500);

        // then
        assertThat(result).isSameAs(graph);
    }
}
