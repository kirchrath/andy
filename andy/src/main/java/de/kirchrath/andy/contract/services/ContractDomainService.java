package de.kirchrath.andy.contract.services;

import de.kirchrath.andy.contract.api.ContractEventDto;
import java.util.List;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.analysis.api.AnalysisContractEventDto;
import de.kirchrath.andy.contract.api.ContractIntervalDto;
import de.kirchrath.andy.contract.api.NoticeUnitDto;
import de.kirchrath.andy.contract.converter.ContractConverter;
import de.kirchrath.andy.contract.data.entity.Contract;
import de.kirchrath.andy.contract.data.entity.ContractStatus;
import de.kirchrath.andy.contract.data.repository.ContractRepository;
import de.kirchrath.andy.contract.dto.ContractContentDto;
import de.kirchrath.andy.contract.dto.ContractDto;
import de.kirchrath.andy.contract.dto.ContractListDto;
import de.kirchrath.andy.contract.dto.ContractUpdateDto;
import de.kirchrath.andy.contract.exception.ContractNotFoundException;
import de.kirchrath.andy.contract.exception.ContractVersionConflictException;
import de.kirchrath.andy.platform.api.CurrentUser;
import de.kirchrath.andy.platform.api.TimeProvider;

/** The contracts of the tenant of the context; every member may change them. */
@Service
@Transactional
public class ContractDomainService {

    private final ContractRepository repository;
    private final ContractConverter converter;
    private final TimeProvider timeProvider;
    private final CurrentUser currentUser;
    private final ApplicationEventPublisher eventPublisher;

    public ContractDomainService(ContractRepository repository, ContractConverter converter, TimeProvider timeProvider,
            CurrentUser currentUser, ApplicationEventPublisher eventPublisher) {
        this.repository = repository;
        this.converter = converter;
        this.timeProvider = timeProvider;
        this.currentUser = currentUser;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public ContractListDto listContracts() {
        var today = today();
        Comparator<Contract> order = Comparator
                .comparing((Contract contract) -> contract.status() == ContractStatus.TERMINATED)
                .thenComparing(contract -> converter.nextCancellationDate(contract, today).orElse(null),
                        Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(contract -> contract.title().toLowerCase())
                .thenComparing(Contract::id);
        return new ContractListDto(repository.findAll().stream().sorted(order).map(contract -> converter.toDto(contract, today)).toList());
    }

    @Transactional(readOnly = true)
    public boolean exists(UUID id) {
        return repository.existsById(id);
    }

    @Transactional(readOnly = true)
    public ContractDto getContract(UUID id) {
        return converter.toDto(find(id), today());
    }

    public ContractDto createContract(ContractContentDto content) {
        return save(converter.toNewContract(content, currentUser.id().orElse(null)));
    }

    /** Creates the contract the analysis found; an event delivered again (same contract id) changes nothing. */
    public void createFromAnalysis(AnalysisContractEventDto event) {
        if (repository.existsById(event.id())) {
            return;
        }
        var content = new ContractContentDto(event.provider(), event.title(), event.contractNumber(), event.startDate(),
                event.durationMonths(), event.noticeAmount(),
                event.noticeUnit() == null ? null : NoticeUnitDto.valueOf(event.noticeUnit().name()), event.costAmount(),
                event.costCurrency(), event.costInterval() == null ? null : ContractIntervalDto.valueOf(event.costInterval().name()),
                null, null);
        save(converter.toNewContract(content, event.triggeredBy()).withId(event.id()));
    }

    public ContractDto updateContract(UUID id, ContractUpdateDto update) {
        var contract = find(id);
        if (!contract.version().equals(update.version())) {
            throw new ContractVersionConflictException(id, update.version(), contract.version());
        }
        return save(converter.apply(contract, update.content()));
    }

    /** The contract is terminated and ends on {@code endDate}; its task to cancel is done. */
    public ContractDto terminateContract(UUID id, LocalDate endDate) {
        return save(find(id).toBuilder().status(ContractStatus.TERMINATED).endDate(endDate).build());
    }

    /** The termination is taken back. */
    public ContractDto reactivateContract(UUID id) {
        return save(find(id).toBuilder().status(ContractStatus.ACTIVE).endDate(null).build());
    }

    /** Sends the task to cancel again for every running contract with a date, so the task of a renewed term appears without a change. */
    public void refreshTasks() {
        var today = today();
        repository.findAll().stream().filter(contract -> contract.status() == ContractStatus.ACTIVE)
                .map(contract -> converter.toTaskEvent(contract, today, false)).filter(task -> !task.closed())
                .forEach(task -> eventPublisher.publishEvent(new ContractTaskChangedEvent(task)));
    }

    public void deleteContract(UUID id) {
        var contract = find(id);
        repository.delete(contract);
        var today = today();
        eventPublisher.publishEvent(new ContractChangedEvent(converter.toDeletedEventDto(contract, today),
                converter.toTaskEvent(contract, today, true)));
    }

    private Contract find(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ContractNotFoundException(id));
    }

    private ContractDto save(Contract contract) {
        var saved = repository.save(contract);
        var today = today();
        eventPublisher.publishEvent(new ContractChangedEvent(converter.toEventDto(saved, today),
                converter.toTaskEvent(saved, today, false)));
        return converter.toDto(saved, today);
    }

    private LocalDate today() {
        return timeProvider.now().toLocalDate();
    }

    /** All contracts as events, for the graph to be built anew. */
    @Transactional(readOnly = true)
    public List<ContractEventDto> events() {
        var today = today();
        return repository.findAll().stream().map(contract -> converter.toEventDto(contract, today)).toList();
    }
}
