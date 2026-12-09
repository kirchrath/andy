package de.kirchrath.andy.ask.services;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Stream;

import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.ask.data.entity.AskItem;
import de.kirchrath.andy.ask.converter.AskItemMapper;
import de.kirchrath.andy.ask.dto.AskItemDto;
import de.kirchrath.andy.ask.dto.AskKindDto;
import de.kirchrath.andy.ask.dto.AskSearchDto;
import de.kirchrath.andy.ask.data.repository.AskItemRepository;

/** Searches the items of the tenant of the context. Kind, time and project restrict in the database, the rest of a search is applied to those. */
@Service
@Transactional(readOnly = true)
public class AskItemDomainService {

    private final JdbcAggregateTemplate aggregateTemplate;
    private final AskItemRepository repository;
    private final AskItemMapper mapper;

    public AskItemDomainService(JdbcAggregateTemplate aggregateTemplate, AskItemRepository repository, AskItemMapper mapper) {
        this.aggregateTemplate = aggregateTemplate;
        this.repository = repository;
        this.mapper = mapper;
    }

    /** The items that match, the ones that belong to the earliest time first, those without a time last. */
    public List<AskItemDto> find(AskSearchDto search) {
        var criteria = Criteria.empty();
        if (search.kinds() != null && !search.kinds().isEmpty()) {
            criteria = criteria.and(Criteria.where("kind").in(search.kinds().stream().map(mapper::toEntity).toList()));
        }
        if (search.from() != null) {
            criteria = criteria.and(Criteria.where("startsAt").greaterThanOrEquals(search.from()));
        }
        if (search.until() != null) {
            criteria = criteria.and(Criteria.where("startsAt").lessThan(search.until()));
        }
        if (search.project() != null) {
            criteria = criteria.and(Criteria.where("projectId").is(search.project()));
        }
        var words = words(search.text());
        var tag = search.tag() == null || search.tag().isBlank() ? null : search.tag().strip().toLowerCase(Locale.ROOT);
        return stream(aggregateTemplate.findAll(Query.query(criteria), AskItem.class))
                .filter(item -> search.active() == null || item.active() == search.active())
                .filter(item -> tag == null || item.tags().stream().anyMatch(candidate -> candidate.equalsIgnoreCase(tag)))
                .filter(item -> matches(item, words))
                .sorted(Comparator.comparing(AskItem::startsAt, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(AskItem::title))
                .map(mapper::toDto)
                .toList();
    }

    /** @return the item; {@code null} if there is none with the id */
    public AskItemDto get(UUID id) {
        return repository.findById(id).map(mapper::toDto).orElse(null);
    }

    public List<AskItemDto> get(java.util.Collection<UUID> ids) {
        return stream(repository.findAllById(ids)).map(mapper::toDto).toList();
    }

    public List<AskItemDto> projects() {
        return find(new AskSearchDto(java.util.Set.of(AskKindDto.PROJECT), null, null, null, null, null, null));
    }

    private static boolean matches(AskItem item, List<String> words) {
        if (words.isEmpty()) {
            return true;
        }
        var haystack = (item.title() + "\n" + item.body() + "\n" + String.join(" ", item.tags())).toLowerCase(Locale.ROOT);
        return words.stream().allMatch(haystack::contains);
    }

    private static List<String> words(String text) {
        return text == null ? List.of() : Stream.of(text.toLowerCase(Locale.ROOT).split("\\s+")).filter(word -> !word.isBlank()).toList();
    }

    private static <T> Stream<T> stream(Iterable<T> iterable) {
        return java.util.stream.StreamSupport.stream(iterable.spliterator(), false);
    }
}
