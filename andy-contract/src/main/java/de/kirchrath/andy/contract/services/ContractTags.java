package de.kirchrath.andy.contract.services;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.contract.data.entity.Contract;
import de.kirchrath.andy.contract.data.entity.ContractTag;
import de.kirchrath.andy.contract.data.repository.ContractTagRepository;

/**
 * The tags of contracts. They are stored in an own table; the contract carries them as a transient list, which this class fills
 * and replaces. Tags are lowercase, trimmed, have single spaces, are at most {@value #MAX_LENGTH} characters long and
 * a contract has at most {@value #MAX_TAGS} of them.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class ContractTags {

    public static final int MAX_TAGS = 20;
    public static final int MAX_LENGTH = 30;

    private final ContractTagRepository contractTagRepository;
    private final JdbcAggregateTemplate aggregateTemplate;

    public ContractTags(ContractTagRepository contractTagRepository, JdbcAggregateTemplate aggregateTemplate) {
        this.contractTagRepository = contractTagRepository;
        this.aggregateTemplate = aggregateTemplate;
    }

    /** Trimmed, lowercase, single spaces, without a leading "#", cut to the maximum length, no duplicates. */
    @Transactional(propagation = Propagation.SUPPORTS)
    public List<String> normalize(List<String> tags) {
        if (tags == null) {
            return List.of();
        }
        return tags.stream()
                .filter(Objects::nonNull)
                .map(tag -> tag.strip().replaceFirst("^#+", "").strip().toLowerCase(Locale.ROOT).replaceAll("\\s+", " "))
                .map(tag -> tag.length() > MAX_LENGTH ? tag.substring(0, MAX_LENGTH).strip() : tag)
                .filter(tag -> !tag.isEmpty())
                .distinct()
                .limit(MAX_TAGS)
                .toList();
    }

    public Contract load(Contract contract) {
        return contract.toBuilder().tags(names(contractTagRepository.findByContractId(contract.id()))).build();
    }

    /** The contracts with their tags, loaded with one query. */
    public List<Contract> load(List<Contract> contracts) {
        var byId = contractTagRepository.findByContractIdIn(contracts.stream().map(Contract::id).toList()).stream()
                .collect(Collectors.groupingBy(ContractTag::contractId));
        return contracts.stream()
                .map(contract -> contract.toBuilder().tags(names(byId.getOrDefault(contract.id(), List.of()))).build())
                .toList();
    }

    /** Replaces the tags of the saved contract by the normalized given ones and returns the contract with them. */
    public Contract replace(Contract contract, List<String> tags) {
        var normalized = normalize(tags);
        contractTagRepository.deleteByContractId(contract.id());
        aggregateTemplate.insertAll(normalized.stream().map(tag -> new ContractTag(null, contract.id(), tag)).toList());
        return contract.toBuilder().tags(normalized.stream().sorted().toList()).build();
    }

    /** The ids of the contracts that have the tag. */
    public Set<UUID> idsOf(String tag) {
        return contractTagRepository.findByTag(normalizeOne(tag)).stream()
                .map(ContractTag::contractId)
                .collect(Collectors.toUnmodifiableSet());
    }

    /** All tags of the given contracts, sorted. */
    public List<String> tagsOf(Collection<UUID> contractIds) {
        return contractTagRepository.findByContractIdIn(contractIds).stream()
                .map(ContractTag::tag)
                .distinct()
                .sorted(Comparator.naturalOrder())
                .toList();
    }

    private String normalizeOne(String tag) {
        var normalized = normalize(List.of(tag));
        return normalized.isEmpty() ? "" : normalized.getFirst();
    }

    private List<String> names(List<ContractTag> tags) {
        return tags.stream().map(ContractTag::tag).sorted().toList();
    }
}
