package de.kirchrath.andy.core.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;

import de.kirchrath.andy.core.converter.LifeAreaConverter;
import de.kirchrath.andy.core.converter.LifeAreaMapperImpl;
import de.kirchrath.andy.core.converter.ProjectProjectionConverter;
import de.kirchrath.andy.core.converter.ProjectProjectionMapperImpl;
import de.kirchrath.andy.core.data.entity.EventData;
import de.kirchrath.andy.core.data.entity.EventSource;
import de.kirchrath.andy.core.data.entity.InboundEvent;
import de.kirchrath.andy.core.data.entity.InboundEventStatus;
import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.core.data.entity.ProjectProjection;
import de.kirchrath.andy.core.data.entity.ProjectStatus;
import de.kirchrath.andy.core.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.core.dto.LifeAreaDto;
import de.kirchrath.andy.core.dto.ProjectDecisionDto;
import de.kirchrath.andy.core.dto.ProjectSuggestionDto;
import de.kirchrath.andy.core.outbound.ProjectDecisionClient;

class ProjectAssignerTest {

    private static final UUID PROJECT_ID = UUID.fromString("7a1c3e5f-9b2d-4f60-8a1b-2c3d4e5f6a7b");
    private static final UUID NEW_ID = UUID.fromString("1c2d3e4f-5a6b-4c7d-8e9f-0a1b2c3d4e5f");
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-11-29T10:00:00+01:00");
    private static final Set<ProjectStatus> CHOOSABLE = Set.of(ProjectStatus.ACTIVE, ProjectStatus.PROPOSED);

    private final ProjectProjectionRepository projectProjectionRepository = mock(ProjectProjectionRepository.class);
    private final JdbcAggregateTemplate aggregateTemplate = mock(JdbcAggregateTemplate.class);
    private final ProjectDecisionClient projectDecisionClient = mock(ProjectDecisionClient.class);
    private final UuidProvider uuidProvider = mock(UuidProvider.class);
    private final TimeProvider timeProvider = mock(TimeProvider.class);
    private final LifeAreaConverter lifeAreaConverter = new LifeAreaConverter(new LifeAreaMapperImpl());
    private final ProjectAssigner projectAssigner = new ProjectAssigner(
            projectProjectionRepository,
            aggregateTemplate,
            projectDecisionClient,
            new ProjectProjectionConverter(new ProjectProjectionMapperImpl(), lifeAreaConverter),
            lifeAreaConverter,
            uuidProvider,
            timeProvider);

    @Test
    void thatAnActiveChosenProjectOfTheAreaShouldResultIntoThatProjectWithoutAskingTheAi() {
        // given
        when(projectProjectionRepository.findByProjectId(PROJECT_ID))
                .thenReturn(Optional.of(project(LifeArea.PERSONAL, ProjectStatus.ACTIVE)));

        // when
        var assignment = projectAssigner.assign(inbound(PROJECT_ID), input());

        // then
        assertThat(assignment).isEqualTo(new ProjectAssignment(PROJECT_ID, null));
        verifyNoInteractions(projectDecisionClient);
    }

    @Test
    void thatAChosenProjectThatIsNotUsableShouldResultIntoTheDecisionOfTheAi() {
        // given
        when(projectProjectionRepository.findByProjectId(PROJECT_ID))
                .thenReturn(Optional.of(project(LifeArea.WORK, ProjectStatus.ACTIVE)))
                .thenReturn(Optional.of(project(LifeArea.PERSONAL, ProjectStatus.ARCHIVED)))
                .thenReturn(Optional.empty());
        when(projectProjectionRepository.findByAreaAndStatusIn(LifeArea.PERSONAL, CHOOSABLE)).thenReturn(List.of());
        when(projectDecisionClient.decide(any(), any(), any())).thenReturn(null);

        // when
        var other = projectAssigner.assign(inbound(PROJECT_ID), input());
        var archived = projectAssigner.assign(inbound(PROJECT_ID), input());
        var unknown = projectAssigner.assign(inbound(PROJECT_ID), input());

        // then
        assertThat(other).isEqualTo(new ProjectAssignment(null, null));
        assertThat(archived).isEqualTo(other);
        assertThat(unknown).isEqualTo(other);
    }

    @Test
    void thatTheAiChoosingAnExistingProjectShouldResultIntoThatProject() {
        // given
        var projects = List.of(project(LifeArea.PERSONAL, ProjectStatus.PROPOSED));
        when(projectProjectionRepository.findByAreaAndStatusIn(LifeArea.PERSONAL, CHOOSABLE)).thenReturn(projects);
        when(projectDecisionClient.decide(LifeArea.PERSONAL, "Order boxes", projects))
                .thenReturn(new ProjectDecisionDto(PROJECT_ID, null));

        // when
        var assignment = projectAssigner.assign(inbound(null), input());

        // then
        assertThat(assignment).isEqualTo(new ProjectAssignment(PROJECT_ID, null));
    }

    @Test
    void thatAnEmptyDecisionOrAnUnknownProjectIdOrABlankProposalShouldResultIntoNoProject() {
        // given
        when(projectProjectionRepository.findByAreaAndStatusIn(LifeArea.PERSONAL, CHOOSABLE)).thenReturn(List.of());
        when(projectDecisionClient.decide(any(), any(), any()))
                .thenReturn(null)
                .thenReturn(new ProjectDecisionDto(PROJECT_ID, null))
                .thenReturn(new ProjectDecisionDto(null, null))
                .thenReturn(new ProjectDecisionDto(null, new ProjectSuggestionDto(null, null)))
                .thenReturn(new ProjectDecisionDto(null, new ProjectSuggestionDto("  ", null)));

        // when / then
        for (var i = 0; i < 5; i++) {
            assertThat(projectAssigner.assign(inbound(null), input())).isEqualTo(new ProjectAssignment(null, null));
        }
        verify(aggregateTemplate, never()).insert(any(ProjectProjection.class));
    }

    @Test
    void thatAProposalWithTheNameOfAnExistingProjectShouldResultIntoThatProject() {
        // given
        when(projectProjectionRepository.findByAreaAndStatusIn(LifeArea.PERSONAL, CHOOSABLE)).thenReturn(List.of());
        when(projectDecisionClient.decide(any(), any(), any()))
                .thenReturn(new ProjectDecisionDto(null, new ProjectSuggestionDto(" Move ", null)));
        when(projectProjectionRepository.findByAreaAndNameKeyAndStatusNot(
                        LifeArea.PERSONAL, "move", ProjectStatus.REJECTED))
                .thenReturn(Optional.of(project(LifeArea.PERSONAL, ProjectStatus.ARCHIVED)));

        // when
        var assignment = projectAssigner.assign(inbound(null), input());

        // then
        assertThat(assignment).isEqualTo(new ProjectAssignment(PROJECT_ID, null));
        verify(aggregateTemplate, never()).insert(any(ProjectProjection.class));
    }

    @Test
    void thatANewProposalShouldResultIntoAKnownProposedProjectAndAProposalEvent() {
        // given
        when(projectProjectionRepository.findByAreaAndStatusIn(LifeArea.WORK, CHOOSABLE)).thenReturn(List.of());
        when(projectDecisionClient.decide(eq(LifeArea.WORK), any(), any()))
                .thenReturn(new ProjectDecisionDto(null, new ProjectSuggestionDto(" Relaunch ", "New website")));
        when(projectProjectionRepository.findByAreaAndNameKeyAndStatusNot(
                        LifeArea.WORK, "relaunch", ProjectStatus.REJECTED))
                .thenReturn(Optional.empty());
        when(uuidProvider.randomUuid()).thenReturn(NEW_ID);
        when(timeProvider.now()).thenReturn(NOW);

        // when
        var assignment = projectAssigner.assign(inboundOf(LifeArea.WORK), input());

        // then
        assertThat(assignment.projectId()).isEqualTo(NEW_ID);
        assertThat(assignment.proposal().id()).isEqualTo(NEW_ID);
        assertThat(assignment.proposal().audit().createdDate()).isEqualTo(NOW);
        assertThat(assignment.proposal().data().name()).isEqualTo("Relaunch");
        assertThat(assignment.proposal().data().description()).isEqualTo("New website");
        assertThat(assignment.proposal().data().area()).isEqualTo(LifeAreaDto.WORK);
        var captor = ArgumentCaptor.forClass(ProjectProjection.class);
        verify(aggregateTemplate).insert(captor.capture());
        assertThat(captor.getValue()).isEqualTo(new ProjectProjection(
                null, NEW_ID, -1, LifeArea.WORK, "Relaunch", "relaunch", "New website", ProjectStatus.PROPOSED));
    }

    private static ProjectProjection project(LifeArea area, ProjectStatus status) {
        return new ProjectProjection(UUID.randomUUID(), PROJECT_ID, 1, area, "Move", "move", null, status);
    }

    private static AnalysisInput input() {
        return new AnalysisInput(LifeArea.PERSONAL, "Order boxes", null, NOW);
    }

    private static InboundEvent inbound(UUID projectId) {
        return inbound(LifeArea.PERSONAL, projectId);
    }

    private static InboundEvent inboundOf(LifeArea area) {
        return inbound(area, null);
    }

    private static InboundEvent inbound(LifeArea area, UUID projectId) {
        return new InboundEvent(
                UUID.randomUUID(), EventSource.MANUAL, null, area, projectId, new EventData("{}"),
                InboundEventStatus.RECEIVED, 0, NOW, NOW, 0L);
    }
}
