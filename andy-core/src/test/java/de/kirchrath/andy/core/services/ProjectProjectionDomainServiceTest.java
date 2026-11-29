package de.kirchrath.andy.core.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;

import de.kirchrath.andy.core.converter.LifeAreaConverter;
import de.kirchrath.andy.core.converter.LifeAreaMapperImpl;
import de.kirchrath.andy.core.converter.ProjectProjectionConverter;
import de.kirchrath.andy.core.converter.ProjectProjectionMapperImpl;
import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.core.data.entity.ProjectProjection;
import de.kirchrath.andy.core.data.entity.ProjectStatus;
import de.kirchrath.andy.core.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.core.dto.project.AuditDto;
import de.kirchrath.andy.core.dto.project.LifeAreaDto;
import de.kirchrath.andy.core.dto.project.ProjectDataDto;
import de.kirchrath.andy.core.dto.project.ProjectEventDto;
import de.kirchrath.andy.core.dto.project.ProjectStatusDto;

class ProjectProjectionDomainServiceTest {

    private static final UUID PROJECT_ID = UUID.fromString("7a1c3e5f-9b2d-4f60-8a1b-2c3d4e5f6a7b");
    private static final UUID PROJECTION_ID = UUID.fromString("0b8f3a52-5a0e-4d7f-9f43-2f1c7f0f4a11");

    private final ProjectProjectionRepository projectProjectionRepository = mock(ProjectProjectionRepository.class);
    private final JdbcAggregateTemplate aggregateTemplate = mock(JdbcAggregateTemplate.class);
    private final ProjectProjectionDomainService projectProjectionDomainService = new ProjectProjectionDomainService(
            projectProjectionRepository,
            aggregateTemplate,
            new ProjectProjectionConverter(
                    new ProjectProjectionMapperImpl(), new LifeAreaConverter(new LifeAreaMapperImpl())));

    @Test
    void thatProcessingAnUnknownProjectShouldResultIntoANewProjection() {
        // given
        when(projectProjectionRepository.findByProjectId(PROJECT_ID)).thenReturn(Optional.empty());

        // when
        projectProjectionDomainService.process(event(3L, " Move ", ProjectStatusDto.ACTIVE));

        // then
        var captor = ArgumentCaptor.forClass(ProjectProjection.class);
        verify(aggregateTemplate).insert(captor.capture());
        assertThat(captor.getValue()).isEqualTo(new ProjectProjection(
                null, PROJECT_ID, 3L, LifeArea.PERSONAL, " Move ", "move", "Flat", ProjectStatus.ACTIVE));
    }

    @Test
    void thatProcessingANewerVersionShouldResultIntoAnUpdatedProjection() {
        // given
        var known = new ProjectProjection(
                PROJECTION_ID, PROJECT_ID, -1, LifeArea.PERSONAL, "Move", "move", null, ProjectStatus.PROPOSED);
        when(projectProjectionRepository.findByProjectId(PROJECT_ID)).thenReturn(Optional.of(known));

        // when
        projectProjectionDomainService.process(event(0L, "Moving", ProjectStatusDto.REJECTED));

        // then
        verify(projectProjectionRepository).save(new ProjectProjection(
                PROJECTION_ID, PROJECT_ID, 0L, LifeArea.PERSONAL, "Moving", "moving", "Flat", ProjectStatus.REJECTED));
    }

    @Test
    void thatProcessingAnOlderOrTheSameVersionShouldResultIntoNoChange() {
        // given
        var known = new ProjectProjection(
                PROJECTION_ID, PROJECT_ID, 3, LifeArea.PERSONAL, "Move", "move", null, ProjectStatus.ACTIVE);
        when(projectProjectionRepository.findByProjectId(PROJECT_ID)).thenReturn(Optional.of(known));

        // when
        projectProjectionDomainService.process(event(3L, "Moving", ProjectStatusDto.ARCHIVED));
        projectProjectionDomainService.process(event(2L, "Moving", ProjectStatusDto.ARCHIVED));

        // then
        verify(projectProjectionRepository, times(2)).findByProjectId(PROJECT_ID);
        verifyNoMoreInteractions(projectProjectionRepository, aggregateTemplate);
    }

    private static ProjectEventDto event(long version, String name, ProjectStatusDto status) {
        return new ProjectEventDto()
                .id(PROJECT_ID)
                .audit(new AuditDto().version(version))
                .data(new ProjectDataDto()
                        .name(name)
                        .description("Flat")
                        .area(LifeAreaDto.PERSONAL)
                        .status(status));
    }
}
