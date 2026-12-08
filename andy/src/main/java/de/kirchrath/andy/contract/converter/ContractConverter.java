package de.kirchrath.andy.contract.converter;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.contract.api.ContractDataDto;
import de.kirchrath.andy.contract.api.ContractEventDto;
import de.kirchrath.andy.contract.api.ContractStatusDto;
import de.kirchrath.andy.contract.api.ContractTaskEventDto;
import de.kirchrath.andy.contract.config.ContractProperties;
import de.kirchrath.andy.contract.data.entity.Contract;
import de.kirchrath.andy.contract.data.entity.ContractStatus;
import de.kirchrath.andy.contract.dto.ContractContentDto;
import de.kirchrath.andy.contract.dto.ContractDto;

@Component
public class ContractConverter {

    private final ContractMapper mapper;
    private final ContractProperties properties;

    public ContractConverter(ContractMapper mapper, ContractProperties properties) {
        this.mapper = mapper;
        this.properties = properties;
    }

    /** An active contract a member entered; the task to cancel belongs to the member. */
    public Contract toNewContract(ContractContentDto content, String triggeredBy) {
        return apply(Contract.builder().id(UUID.randomUUID()).status(ContractStatus.ACTIVE).triggeredBy(triggeredBy).build(),
                content).toBuilder().edited(false).build();
    }

    /** The content of a contract replaced by what a member entered; the contract counts as edited from now on. */
    public Contract apply(Contract contract, ContractContentDto content) {
        return contract.toBuilder()
                .provider(content.provider())
                .title(content.title().strip())
                .contractNumber(content.contractNumber())
                .startDate(content.startDate())
                .durationMonths(content.durationMonths())
                .noticeAmount(content.noticeAmount())
                .noticeUnit(content.noticeUnit() == null ? null : mapper.toEntity(content.noticeUnit()))
                .costAmount(content.costAmount())
                .costCurrency(content.costCurrency())
                .costInterval(content.costInterval() == null ? null : mapper.toEntity(content.costInterval()))
                .cancellationDate(content.cancellationDate())
                .leadWeeks(content.leadWeeks() == null ? properties.defaultLeadWeeks() : content.leadWeeks())
                .edited(true)
                .build();
    }

    /** The last day to give notice for the next end of the term: the one a member set while it is ahead, otherwise the computed one. */
    public Optional<LocalDate> nextCancellationDate(Contract contract, LocalDate today) {
        if (contract.cancellationDate() != null && !contract.cancellationDate().isBefore(today)) {
            return Optional.of(contract.cancellationDate());
        }
        return CancellationDates.next(contract.startDate(), contract.durationMonths(), contract.noticeAmount(),
                contract.noticeUnit(), today);
    }

    public ContractDto toDto(Contract contract, LocalDate today) {
        var event = toEventDto(contract, today);
        return new ContractDto(event.id(), event.data(), event.audit());
    }

    public ContractEventDto toEventDto(Contract contract, LocalDate today) {
        return new ContractEventDto(contract.id(), mapper.toAuditDto(contract), toDataDto(contract, today, false));
    }

    /** The last event of a contract that is removed. */
    public ContractEventDto toDeletedEventDto(Contract contract, LocalDate today) {
        return new ContractEventDto(contract.id(), mapper.toAuditDto(contract), toDataDto(contract, today, true));
    }

    private ContractDataDto toDataDto(Contract contract, LocalDate today, boolean deleted) {
        var next = nextCancellationDate(contract, today);
        var setByMember = contract.cancellationDate() != null && next.filter(contract.cancellationDate()::equals).isPresent();
        return new ContractDataDto(contract.provider(), contract.title(), contract.contractNumber(), contract.startDate(),
                contract.durationMonths(), contract.noticeAmount(),
                contract.noticeUnit() == null ? null : mapper.toDto(contract.noticeUnit()), contract.costAmount(),
                contract.costCurrency(), contract.costInterval() == null ? null : mapper.toDto(contract.costInterval()),
                next.orElse(null), setByMember, contract.leadWeeks(), statusOf(contract, today), contract.endDate(),
                contract.edited(), deleted);
    }

    private static ContractStatusDto statusOf(Contract contract, LocalDate today) {
        if (contract.status() == ContractStatus.ACTIVE) {
            return ContractStatusDto.ACTIVE;
        }
        return contract.endDate().isBefore(today) ? ContractStatusDto.ENDED : ContractStatusDto.TERMINATED;
    }

    /** The id of the one task that belongs to a contract. */
    public static UUID taskIdOf(UUID contractId) {
        return UUID.nameUUIDFromBytes(("contract-cancellation:" + contractId).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * The task to cancel the contract: due {@code leadWeeks} before the last day to give notice; closed if the contract is terminated
     * or removed or has no such day.
     */
    public ContractTaskEventDto toTaskEvent(Contract contract, LocalDate today, boolean removed) {
        var next = removed || contract.status() == ContractStatus.TERMINATED
                ? Optional.<LocalDate>empty()
                : nextCancellationDate(contract, today);
        return new ContractTaskEventDto(taskIdOf(contract.id()), contract.id(), contract.triggeredBy(),
                properties.taskTitle().formatted(contract.title()),
                next.map(date -> properties.taskDescription().formatted(date, contract.provider() == null ? "" : contract.provider()))
                        .orElse(null),
                next.map(date -> date.minusWeeks(contract.leadWeeks()).atStartOfDay(ZoneId.systemDefault()).toOffsetDateTime())
                        .orElse(null),
                next.isEmpty());
    }
}
