package de.kirchrath.andy.contract.services;

import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.contract.converter.ContractConverter;
import de.kirchrath.andy.contract.data.entity.CoreContractProjection;
import de.kirchrath.andy.contract.data.entity.Contract;
import de.kirchrath.andy.contract.data.entity.ContractSource;
import de.kirchrath.andy.contract.data.entity.ProjectStatus;
import de.kirchrath.andy.contract.data.repository.CoreContractProjectionRepository;
import de.kirchrath.andy.contract.data.repository.ContractRepository;
import de.kirchrath.andy.contract.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.contract.dto.core.ContractEventDto;
import lombok.extern.slf4j.Slf4j;

/** Processes contract events of andy-core: only newer versions pass the projection and create or update the contract. */
@Slf4j
@Service
@Transactional
public class CoreContractDomainService {

    private final CoreContractProjectionRepository projectionRepository;
    private final ProjectProjectionRepository projectProjectionRepository;
    private final ContractRepository contractRepository;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final ContractTags contractTags;
    private final ContractConverter contractConverter;
    private final ApplicationEventPublisher eventPublisher;

    public CoreContractDomainService(
            CoreContractProjectionRepository projectionRepository,
            ProjectProjectionRepository projectProjectionRepository,
            ContractRepository contractRepository,
            JdbcAggregateTemplate aggregateTemplate,
            ContractTags contractTags,
            ContractConverter contractConverter,
            ApplicationEventPublisher eventPublisher) {
        this.projectionRepository = projectionRepository;
        this.projectProjectionRepository = projectProjectionRepository;
        this.contractRepository = contractRepository;
        this.aggregateTemplate = aggregateTemplate;
        this.contractTags = contractTags;
        this.contractConverter = contractConverter;
        this.eventPublisher = eventPublisher;
    }

    public void process(ContractEventDto event) {
        var coreVersion = event.getAudit().getVersion();
        var projection = projectionRepository.findByCoreContractId(event.getId());
        if (projection.isEmpty()) {
            // The projection has no optimistic lock, so Spring Data cannot tell a new one from an existing one.
            aggregateTemplate.insert(new CoreContractProjection(null, event.getId(), coreVersion));
            publish(contractTags.replace(
                    contractRepository.save(contractConverter.fromCore(event, usableProject(event))), event.getData().getTags()));
            return;
        }
        if (projection.get().version() >= coreVersion) {
            log.debug("Ignored core contract {} in version {}; version {} was processed already",
                    event.getId(), coreVersion, projection.get().version());
            return;
        }
        projectionRepository.save(projection.get().withVersion(coreVersion));
        var contract = contractTags.load(contractRepository.findBySourceAndSourceId(ContractSource.CORE, event.getId()).orElseThrow());
        if (contract.edited()) {
            log.debug("Kept edited contract {}; core contract {} version {} is not applied", contract.id(), event.getId(),
                    coreVersion);
            return;
        }
        publish(contractTags.replace(
                contractRepository.save(contractConverter.applyCore(contract, event, usableProject(event))), event.getData().getTags()));
    }

    /** A project that was rejected already (its event can overtake the one of the contract) is not assigned. */
    private UUID usableProject(ContractEventDto event) {
        var projectId = event.getProjectId();
        if (projectId == null) {
            return null;
        }
        return projectProjectionRepository.findByProjectId(projectId)
                .filter(project -> project.status() == ProjectStatus.REJECTED)
                .isPresent() ? null : projectId;
    }

    private void publish(Contract contract) {
        eventPublisher.publishEvent(new ContractChangedEvent(contractConverter.toEventDto(contract)));
    }
}
