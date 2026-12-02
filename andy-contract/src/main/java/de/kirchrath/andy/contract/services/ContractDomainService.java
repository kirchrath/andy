package de.kirchrath.andy.contract.services;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.contract.converter.ContractConverter;
import de.kirchrath.andy.contract.data.entity.ProjectStatus;
import de.kirchrath.andy.contract.data.entity.Contract;
import de.kirchrath.andy.contract.data.entity.ContractStatus;
import de.kirchrath.andy.contract.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.contract.data.repository.ContractRepository;
import de.kirchrath.andy.contract.dto.LifeAreaDto;
import de.kirchrath.andy.contract.dto.ContractDto;
import de.kirchrath.andy.contract.dto.ContractListDto;
import de.kirchrath.andy.contract.dto.ContractStatusDto;
import de.kirchrath.andy.contract.dto.ContractUpdateDto;
import de.kirchrath.andy.contract.exception.ProjectNotAllowedException;
import de.kirchrath.andy.contract.exception.ContractNotFoundException;
import de.kirchrath.andy.contract.exception.ContractVersionConflictException;

@Service
@Transactional
public class ContractDomainService {

    /** Due contracts first (contracts without due date last), then in the order they arrived. */
    private static final Sort LIST_ORDER =
            Sort.by(Sort.Order.asc(Contract::cancellationDeadline).nullsLast(), Sort.Order.asc(Contract::createdDate));

    private static final Sort DEADLINE_ORDER = Sort.by(Sort.Order.asc("cancellationDeadline"), Sort.Order.asc("createdDate"));
    private static final int SINGLE_PAGE = 1;

    private final ContractRepository contractRepository;
    private final ProjectProjectionRepository projectProjectionRepository;
    private final ContractTags contractTags;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final ContractConverter contractConverter;
    private final TimeProvider timeProvider;
    private final ApplicationEventPublisher eventPublisher;

    public ContractDomainService(
            ContractRepository contractRepository,
            ProjectProjectionRepository projectProjectionRepository,
            ContractTags contractTags,
            JdbcAggregateTemplate aggregateTemplate,
            ContractConverter contractConverter,
            TimeProvider timeProvider,
            ApplicationEventPublisher eventPublisher) {
        this.contractRepository = contractRepository;
        this.projectProjectionRepository = projectProjectionRepository;
        this.contractTags = contractTags;
        this.aggregateTemplate = aggregateTemplate;
        this.contractConverter = contractConverter;
        this.timeProvider = timeProvider;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public ContractListDto listContracts(
            ContractStatusDto status, List<LifeAreaDto> areas, UUID project, String tag, Pageable pageable) {
        var pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), LIST_ORDER);
        var criteria = Criteria.where("area").in(contractConverter.toAreas(areas));
        if (status != null) {
            criteria = criteria.and("status").is(contractConverter.toEntity(status));
        }
        if (project != null) {
            criteria = criteria.and("projectId").is(project);
        }
        if (tag != null) {
            var ids = contractTags.idsOf(tag);
            if (ids.isEmpty()) {
                return new ContractListDto(List.of(), 0, 0);
            }
            criteria = criteria.and("id").in(ids);
        }
        var contracts = aggregateTemplate.findAll(Query.query(criteria), Contract.class, pageRequest);
        var items = contractTags.load(contracts.getContent()).stream().map(contractConverter::toListItemDto).toList();
        return new ContractListDto(items, contracts.getTotalPages(), contracts.getTotalElements());
    }

    /** The tags of the contracts of the given areas, sorted, as suggestions for the tags of a contract. */
    @Transactional(readOnly = true)
    public List<String> listTags(List<LifeAreaDto> areas) {
        var contracts = contractRepository.findByAreaIn(contractConverter.toAreas(areas), Pageable.unpaged());
        return contractTags.tagsOf(contracts.map(Contract::id).getContent());
    }

    /** The contracts (any status) that are due in [from, to), e.g. for the calendar; the earliest first, in one page. */
    @Transactional(readOnly = true)
    public ContractListDto listContractsWithDeadlineInRange(OffsetDateTime from, OffsetDateTime to, List<LifeAreaDto> areas, UUID project) {
        var lifeAreas = contractConverter.toAreas(areas);
        var found = project == null
                ? contractRepository.findByCancellationDeadlineGreaterThanEqualAndCancellationDeadlineLessThanAndAreaIn(
                        from, to, lifeAreas, DEADLINE_ORDER)
                : contractRepository.findByCancellationDeadlineGreaterThanEqualAndCancellationDeadlineLessThanAndAreaInAndProjectId(
                        from, to, lifeAreas, project, DEADLINE_ORDER);
        var items = contractTags.load(found).stream().map(contractConverter::toListItemDto).toList();
        return new ContractListDto(items, SINGLE_PAGE, items.size());
    }

    @Transactional(readOnly = true)
    public ContractDto getContract(UUID id) {
        return contractConverter.toDto(findContract(id));
    }

    public ContractDto updateContract(UUID id, ContractUpdateDto update) {
        var contract = findContract(id);
        if (!contract.version().equals(update.version())) {
            throw new ContractVersionConflictException(id, update.version(), contract.version());
        }
        checkProject(contract, update.projectId());
        return save(contractConverter.applyUpdate(contract, update), update.tags());
    }

    public ContractDto endContract(UUID id) {
        var contract = findContract(id);
        if (contract.status() == ContractStatus.ENDED) {
            return contractConverter.toDto(contract);
        }
        return save(contract.toBuilder().status(ContractStatus.ENDED).cancelledDate(null).edited(true).build());
    }

    public ContractDto cancelContract(UUID id) {
        var contract = findContract(id);
        if (contract.status() == ContractStatus.CANCELLED) {
            return contractConverter.toDto(contract);
        }
        return save(contract.toBuilder().status(ContractStatus.CANCELLED).cancelledDate(timeProvider.now()).edited(true).build());
    }

    public ContractDto reactivateContract(UUID id) {
        var contract = findContract(id);
        if (contract.status() == ContractStatus.ACTIVE) {
            return contractConverter.toDto(contract);
        }
        return save(contract.toBuilder().status(ContractStatus.ACTIVE).cancelledDate(null).edited(true).build());
    }

    /** A project the contract has already is always fine; a new one must be active and of the area of the contract. */
    private void checkProject(Contract contract, UUID projectId) {
        if (projectId == null || projectId.equals(contract.projectId())) {
            return;
        }
        projectProjectionRepository.findByProjectId(projectId)
                .filter(project -> project.area() == contract.area() && project.status() == ProjectStatus.ACTIVE)
                .orElseThrow(() -> new ProjectNotAllowedException(projectId));
    }

    private Contract findContract(UUID id) {
        return contractTags.load(contractRepository.findById(id).orElseThrow(() -> new ContractNotFoundException(id)));
    }

    private ContractDto save(Contract contract) {
        return save(contract, contract.tags());
    }

    private ContractDto save(Contract contract, List<String> tags) {
        var saved = contractTags.replace(contractRepository.save(contract), tags);
        eventPublisher.publishEvent(new ContractChangedEvent(contractConverter.toEventDto(saved)));
        return contractConverter.toDto(saved);
    }
}
