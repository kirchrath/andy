package de.kirchrath.andy.core.services;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.core.dto.project.ProjectEventDto;

class ProjectProjectionApplicationServiceTest {

    private final ProjectProjectionDomainService projectProjectionDomainService = mock(ProjectProjectionDomainService.class);
    private final ProjectProjectionApplicationService projectProjectionApplicationService =
            new ProjectProjectionApplicationService(projectProjectionDomainService);

    @Test
    void thatProcessingAProjectEventShouldResultIntoDelegatingToTheDomainService() {
        // given
        var event = new ProjectEventDto();

        // when
        projectProjectionApplicationService.process(event);

        // then
        verify(projectProjectionDomainService).process(event);
    }
}
