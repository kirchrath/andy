package de.kirchrath.andy.ask.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import de.kirchrath.andy.ask.config.AskProperties;
import de.kirchrath.andy.ask.converter.ElementViewConverter;
import de.kirchrath.andy.ask.data.entity.AskElement;
import de.kirchrath.andy.ask.data.entity.ElementKind;
import de.kirchrath.andy.ask.data.entity.ElementSort;
import de.kirchrath.andy.ask.data.entity.LifeArea;
import de.kirchrath.andy.ask.data.repository.AskElementQueryRepository;
import de.kirchrath.andy.ask.data.query.ElementCriteria;
import de.kirchrath.andy.ask.data.query.ElementHit;
import de.kirchrath.andy.ask.dto.ElementKindDto;
import de.kirchrath.andy.ask.dto.ElementSearchDto;
import de.kirchrath.andy.ask.dto.ElementSortDto;
import de.kirchrath.andy.ask.dto.LifeAreaDto;

class AskQueryDomainServiceTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-02T10:00:00Z");
    private static final ZoneId ZONE = ZoneId.of("Europe/Berlin");

    private final AskElementQueryRepository repository = mock(AskElementQueryRepository.class);
    private final TimeProvider timeProvider = mock(TimeProvider.class);
    private final AskProperties properties = new AskProperties(ZONE, 8, 2, 500, 10, null);
    private final AskQueryDomainService service = new AskQueryDomainService(
            repository, new ElementViewConverter(properties), properties, timeProvider);

    AskQueryDomainServiceTest() {
        when(timeProvider.now()).thenReturn(NOW);
    }

    private static ElementHit hit(String title) {
        return new ElementHit(new AskElement(UUID.randomUUID(), ElementKind.NOTE, LifeArea.WORK, title, null, "ACTIVE", true, null,
                null, null, false, null, null, List.of(), 1, NOW, NOW), null);
    }

    private static ElementSearchDto search(String text, Integer limit) {
        return new ElementSearchDto(null, text, null, null, false, null, null, null, limit);
    }

    @Test
    void givenFewerHitsThanTheLimit_whenSearching_thenTheirNumberIsTheTotalAndNothingIsCounted() {
        // given
        when(repository.search(any())).thenReturn(List.of(hit("A")));

        // when
        var result = service.search(LifeAreaDto.WORK, search("a", null));

        // then
        assertThat(result.total()).isEqualTo(1);
        assertThat(result.truncated()).isFalse();
        assertThat(result.elements()).extracting("title").containsExactly("A");
        verify(repository, never()).count(any());
    }

    @Test
    void givenMoreMatchesThanTheLimit_whenSearching_thenTheTotalIsCountedAndTheResultIsTruncated() {
        // given
        when(repository.search(any())).thenReturn(List.of(hit("A"), hit("B")));
        when(repository.count(any())).thenReturn(5L);

        // when
        var result = service.search(LifeAreaDto.WORK, search(null, 100));

        // then
        assertThat(result.total()).isEqualTo(5);
        assertThat(result.truncated()).isTrue();
        var criteria = ArgumentCaptor.forClass(ElementCriteria.class);
        verify(repository).search(criteria.capture());
        assertThat(criteria.getValue().limit()).isEqualTo(2);
    }

    @Test
    void givenSearchArguments_whenSearching_thenTheyBecomeCriteriaInTheZoneOfTheUser() {
        // given
        var project = UUID.randomUUID();
        when(repository.search(any())).thenReturn(List.of());

        // when
        service.search(LifeAreaDto.PERSONAL, new ElementSearchDto(List.of(ElementKindDto.TASK, ElementKindDto.TASK), "  tax   bill ",
                " Tax ", project, true, LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 13), ElementSortDto.DATE_DESC, 0));

        // then
        var criteria = ArgumentCaptor.forClass(ElementCriteria.class);
        verify(repository).search(criteria.capture());
        assertThat(criteria.getValue()).isEqualTo(new ElementCriteria(LifeArea.PERSONAL, List.of(ElementKind.TASK),
                List.of("tax", "bill"), "Tax", project, false, NOW,
                LocalDate.of(2026, 12, 7).atStartOfDay(ZONE).toOffsetDateTime(),
                LocalDate.of(2026, 12, 14).atStartOfDay(ZONE).toOffsetDateTime(), ElementSort.DATE_DESC, 1));
    }

    @Test
    void givenNoArguments_whenSearching_thenCurrentElementsOfAllKindsMostRecentlyChangedFirstAreSearched() {
        // given
        when(repository.search(any())).thenReturn(List.of());

        // when
        service.search(LifeAreaDto.WORK, new ElementSearchDto(List.of(), "", " ", null, false, null, null, null, null));

        // then
        var criteria = ArgumentCaptor.forClass(ElementCriteria.class);
        verify(repository).search(criteria.capture());
        assertThat(criteria.getValue()).isEqualTo(new ElementCriteria(LifeArea.WORK, List.of(), List.of(), null, null, true, NOW,
                null, null, ElementSort.CHANGED_DESC, 2));
    }

    @Test
    void givenCounts_whenCounting_thenTheyAreReturnedByKind() {
        // given
        when(repository.countByKind(any())).thenReturn(Map.of(ElementKind.TASK, 3L));

        // when
        var counts = service.count(LifeAreaDto.WORK, search(null, null));

        // then
        assertThat(counts).containsExactly(Map.entry(ElementKindDto.TASK, 3L));
    }

    @Test
    void givenAnElement_whenGettingIt_thenItIsReturnedInFullAndAnUnknownIdIsEmpty() {
        // given
        var found = hit("A");
        when(repository.find(LifeArea.WORK, found.element().id())).thenReturn(java.util.Optional.of(found));

        // when / then
        assertThat(service.get(LifeAreaDto.WORK, found.element().id())).get().extracting("title").isEqualTo("A");
        assertThat(service.get(LifeAreaDto.WORK, UUID.randomUUID())).isEmpty();
    }

    @Test
    void givenTags_whenListingThem_thenTheRepositoryIsAskedForAtMostTheLimit() {
        // given
        when(repository.tags(LifeArea.WORK, AskQueryDomainService.MAX_TAGS)).thenReturn(List.of("tax"));

        // when / then
        assertThat(service.tags(LifeAreaDto.WORK)).containsExactly("tax");
    }
}
