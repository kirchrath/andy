package de.kirchrath.luna.core.services;

import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.luna.core.converter.ProjectProjectionConverter;
import de.kirchrath.luna.core.data.repository.ProjectProjectionRepository;
import de.kirchrath.luna.core.dto.project.ProjectEventDto;
import lombok.extern.slf4j.Slf4j;

/** Keeps the copy of the projects of luna-project; only newer versions change it. */
@Slf4j
@Service
@Transactional
public class ProjectProjectionDomainService {

    private final ProjectProjectionRepository projectProjectionRepository;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final ProjectProjectionConverter projectProjectionConverter;

    public ProjectProjectionDomainService(
            ProjectProjectionRepository projectProjectionRepository,
            JdbcAggregateTemplate aggregateTemplate,
            ProjectProjectionConverter projectProjectionConverter) {
        this.projectProjectionRepository = projectProjectionRepository;
        this.aggregateTemplate = aggregateTemplate;
        this.projectProjectionConverter = projectProjectionConverter;
    }

    public void process(ProjectEventDto event) {
        var projection = projectProjectionRepository.findByProjectId(event.getId());
        if (projection.isEmpty()) {
            // The projection has no optimistic lock, so Spring Data cannot tell a new one from an existing one.
            aggregateTemplate.insert(projectProjectionConverter.fromEvent(event));
            return;
        }
        var version = event.getAudit().getVersion();
        if (projection.get().version() >= version) {
            log.debug("Ignored project {} in version {}; version {} was processed already",
                    event.getId(), version, projection.get().version());
            return;
        }
        projectProjectionRepository.save(projectProjectionConverter.applyEvent(projection.get(), event));
    }
}
