package de.kirchrath.luna.core.services;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.luna.core.converter.ProjectProjectionConverter;
import de.kirchrath.luna.core.data.entity.InboundEvent;
import de.kirchrath.luna.core.data.entity.ProjectProjection;
import de.kirchrath.luna.core.data.entity.ProjectStatus;
import de.kirchrath.luna.core.data.repository.ProjectProjectionRepository;
import de.kirchrath.luna.core.dto.AuditDto;
import de.kirchrath.luna.core.dto.ProjectProposalDataDto;
import de.kirchrath.luna.core.dto.ProjectProposalEventDto;
import de.kirchrath.luna.core.dto.ProjectSuggestionDto;
import de.kirchrath.luna.core.converter.LifeAreaConverter;
import de.kirchrath.luna.core.outbound.ProjectDecisionClient;

/**
 * Decides which project the elements of an input get: the project chosen at the input if it is still usable,
 * otherwise the decision of the AI among the projects of the area. The AI may also propose a new project; one that
 * exists already under that name is used instead.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class ProjectAssigner {

    private static final Set<ProjectStatus> CHOOSABLE = Set.of(ProjectStatus.ACTIVE, ProjectStatus.PROPOSED);

    private final ProjectProjectionRepository projectProjectionRepository;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final ProjectDecisionClient projectDecisionClient;
    private final ProjectProjectionConverter projectProjectionConverter;
    private final LifeAreaConverter lifeAreaConverter;
    private final UuidProvider uuidProvider;
    private final TimeProvider timeProvider;

    public ProjectAssigner(
            ProjectProjectionRepository projectProjectionRepository,
            JdbcAggregateTemplate aggregateTemplate,
            ProjectDecisionClient projectDecisionClient,
            ProjectProjectionConverter projectProjectionConverter,
            LifeAreaConverter lifeAreaConverter,
            UuidProvider uuidProvider,
            TimeProvider timeProvider) {
        this.projectProjectionRepository = projectProjectionRepository;
        this.aggregateTemplate = aggregateTemplate;
        this.projectDecisionClient = projectDecisionClient;
        this.projectProjectionConverter = projectProjectionConverter;
        this.lifeAreaConverter = lifeAreaConverter;
        this.uuidProvider = uuidProvider;
        this.timeProvider = timeProvider;
    }

    public ProjectAssignment assign(InboundEvent inboundEvent, AnalysisInput input) {
        if (inboundEvent.projectId() != null && isUsable(inboundEvent)) {
            return new ProjectAssignment(inboundEvent.projectId(), null);
        }
        var projects = projectProjectionRepository.findByAreaAndStatusIn(inboundEvent.area(), CHOOSABLE);
        var decision = projectDecisionClient.decide(inboundEvent.area(), input.text(), projects);
        if (decision == null) {
            return new ProjectAssignment(null, null);
        }
        if (decision.projectId() != null && contains(projects, decision.projectId())) {
            return new ProjectAssignment(decision.projectId(), null);
        }
        return propose(inboundEvent, decision.proposal());
    }

    /** A chosen project that luna-core does not know yet is not usable; the AI decides then. */
    private boolean isUsable(InboundEvent inboundEvent) {
        return projectProjectionRepository.findByProjectId(inboundEvent.projectId())
                .filter(project -> project.area() == inboundEvent.area() && project.status() == ProjectStatus.ACTIVE)
                .isPresent();
    }

    private boolean contains(List<ProjectProjection> projects, UUID projectId) {
        return projects.stream().anyMatch(project -> project.projectId().equals(projectId));
    }

    private ProjectAssignment propose(InboundEvent inboundEvent, ProjectSuggestionDto suggestion) {
        if (suggestion == null || suggestion.name() == null || suggestion.name().isBlank()) {
            return new ProjectAssignment(null, null);
        }
        var existing = projectProjectionRepository.findByAreaAndNameKeyAndStatusNot(
                inboundEvent.area(), projectProjectionConverter.nameKey(suggestion.name()), ProjectStatus.REJECTED);
        if (existing.isPresent()) {
            return new ProjectAssignment(existing.get().projectId(), null);
        }
        var projectId = uuidProvider.randomUuid();
        aggregateTemplate.insert(projectProjectionConverter.proposed(
                projectId, inboundEvent.area(), suggestion.name(), suggestion.description()));
        var now = timeProvider.now();
        var proposal = new ProjectProposalEventDto(
                projectId,
                new AuditDto(now, now, 0L),
                new ProjectProposalDataDto(suggestion.name().strip(), suggestion.description(), lifeAreaConverter.toDto(inboundEvent.area())));
        return new ProjectAssignment(projectId, proposal);
    }
}
