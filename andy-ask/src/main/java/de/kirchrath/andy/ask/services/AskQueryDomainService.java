package de.kirchrath.andy.ask.services;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.ask.config.AskProperties;
import de.kirchrath.andy.ask.converter.ElementViewConverter;
import de.kirchrath.andy.ask.data.entity.ElementKind;
import de.kirchrath.andy.ask.data.entity.ElementSort;
import de.kirchrath.andy.ask.data.repository.AskElementQueryRepository;
import de.kirchrath.andy.ask.data.query.ElementCriteria;
import de.kirchrath.andy.ask.dto.ElementKindDto;
import de.kirchrath.andy.ask.dto.ElementSearchDto;
import de.kirchrath.andy.ask.dto.ElementSearchResultDto;
import de.kirchrath.andy.ask.dto.ElementViewDto;
import de.kirchrath.andy.ask.dto.LifeAreaDto;

/** What the model may look up: searches, counts and single elements of one life area. */
@Service
@Transactional(readOnly = true)
public class AskQueryDomainService {

    /** The most tags the model gets to see. */
    static final int MAX_TAGS = 100;

    private final AskElementQueryRepository repository;
    private final ElementViewConverter converter;
    private final AskProperties askProperties;
    private final TimeProvider timeProvider;

    public AskQueryDomainService(
            AskElementQueryRepository repository,
            ElementViewConverter converter,
            AskProperties askProperties,
            TimeProvider timeProvider) {
        this.repository = repository;
        this.converter = converter;
        this.askProperties = askProperties;
        this.timeProvider = timeProvider;
    }

    public ElementSearchResultDto search(LifeAreaDto area, ElementSearchDto search) {
        var limit = limit(search);
        var criteria = criteria(area, search, limit);
        var now = timeProvider.now();
        var hits = repository.search(criteria);
        var total = hits.size() < limit ? hits.size() : repository.count(criteria);
        var elements = hits.stream().map(hit -> converter.toView(hit, true, now)).toList();
        return new ElementSearchResultDto(total, total > elements.size(), elements);
    }

    /** The number of matching elements per kind. */
    public Map<ElementKindDto, Long> count(LifeAreaDto area, ElementSearchDto search) {
        var counts = new EnumMap<ElementKindDto, Long>(ElementKindDto.class);
        repository.countByKind(criteria(area, search, 1))
                .forEach((kind, total) -> counts.put(ElementKindDto.valueOf(kind.name()), total));
        return counts;
    }

    public Optional<ElementViewDto> get(LifeAreaDto area, UUID id) {
        var now = timeProvider.now();
        return repository.find(converter.toArea(area), id).map(hit -> converter.toView(hit, false, now));
    }

    public List<String> tags(LifeAreaDto area) {
        return repository.tags(converter.toArea(area), MAX_TAGS);
    }

    private int limit(ElementSearchDto search) {
        var requested = search.limit() == null ? askProperties.maxResults() : search.limit();
        return Math.max(1, Math.min(requested, askProperties.maxResults()));
    }

    private ElementCriteria criteria(LifeAreaDto area, ElementSearchDto search, int limit) {
        var zone = converter.zone();
        var words = search.text() == null ? List.<String>of()
                : Arrays.stream(search.text().trim().split("\\s+")).filter(word -> !word.isEmpty()).toList();
        var kinds = search.kinds() == null ? List.<ElementKind>of()
                : search.kinds().stream().map(kind -> ElementKind.valueOf(kind.name())).distinct().toList();
        var sort = search.sort() == null ? ElementSort.CHANGED_DESC : ElementSort.valueOf(search.sort().name());
        return new ElementCriteria(
                converter.toArea(area),
                kinds,
                words,
                search.tag() == null || search.tag().isBlank() ? null : search.tag().trim(),
                search.projectId(),
                !search.includeHistory(),
                timeProvider.now(),
                startOf(search.from()),
                search.to() == null ? null : startOf(search.to().plusDays(1)),
                sort,
                limit);
    }

    private java.time.OffsetDateTime startOf(LocalDate day) {
        return day == null ? null : day.atStartOfDay(converter.zone()).toOffsetDateTime();
    }
}
