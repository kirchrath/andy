package de.kirchrath.andy.contract.services;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.contract.converter.ContractConverter;
import de.kirchrath.andy.contract.converter.ProjectProjectionConverter;
import de.kirchrath.andy.contract.data.entity.ProjectStatus;
import de.kirchrath.andy.contract.data.repository.ContractRepository;
import de.kirchrath.andy.contract.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.contract.dto.project.ProjectEventDto;
import lombok.extern.slf4j.Slf4j;

/**
 * Keeps the copy of the projects of andy-project. A rejected project is taken from the contracts that had it; an
 * archived one stays, so that finished work keeps its project.
 */
@Slf4j
@Service
@Transactional
public class ProjectProjectionDomainService {

    private final ProjectProjectionRepository projectProjectionRepository;
    private final ContractRepository contractRepository;
    private final ContractTags contractTags;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final ProjectProjectionConverter projectProjectionConverter;
    private final ContractConverter contractConverter;
    private final ApplicationEventPublisher eventPublisher;

    public ProjectProjectionDomainService(
            ProjectProjectionRepository projectProjectionRepository,
            ContractRepository contractRepository,
            ContractTags contractTags,
            JdbcAggregateTemplate aggregateTemplate,
            ProjectProjectionConverter projectProjectionConverter,
            ContractConverter contractConverter,
            ApplicationEventPublisher eventPublisher) {
        this.projectProjectionRepository = projectProjectionRepository;
        this.contractRepository = contractRepository;
        this.contractTags = contractTags;
        this.aggregateTemplate = aggregateTemplate;
        this.projectProjectionConverter = projectProjectionConverter;
        this.contractConverter = contractConverter;
        this.eventPublisher = eventPublisher;
    }

    public void process(ProjectEventDto event) {
        var projection = projectProjectionRepository.findByProjectId(event.getId());
        if (projection.isEmpty()) {
            // The projection has no optimistic lock, so Spring Data cannot tell a new one from an existing one.
            aggregateTemplate.insert(projectProjectionConverter.fromEvent(event));
        } else if (projection.get().version() < event.getAudit().getVersion()) {
            projectProjectionRepository.save(projectProjectionConverter.applyEvent(projection.get(), event));
        } else {
            log.debug("Ignored project {} in version {}; version {} was processed already",
                    event.getId(), event.getAudit().getVersion(), projection.get().version());
            return;
        }
        if (projectProjectionConverter.fromEvent(event).status() == ProjectStatus.REJECTED) {
            removeFromContracts(event);
        }
    }

    private void removeFromContracts(ProjectEventDto event) {
        contractTags.load(contractRepository.findByProjectId(event.getId())).forEach(contract -> {
            var saved = contractRepository.save(contract.toBuilder().projectId(null).build()).toBuilder().tags(contract.tags()).build();
            eventPublisher.publishEvent(new ContractChangedEvent(contractConverter.toEventDto(saved)));
        });
    }
}
