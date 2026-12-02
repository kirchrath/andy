package de.kirchrath.andy.ask.converter;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.ask.config.AskProperties;
import de.kirchrath.andy.ask.data.entity.AskElement;
import de.kirchrath.andy.ask.data.entity.ElementKind;
import de.kirchrath.andy.ask.data.entity.LifeArea;
import de.kirchrath.andy.ask.data.query.ElementHit;
import de.kirchrath.andy.ask.dto.ElementKindDto;
import de.kirchrath.andy.ask.dto.LifeAreaDto;

class ElementViewConverterTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-02T10:00:00Z");
    private final ElementViewConverter converter = new ElementViewConverter(
            new AskProperties(ZoneId.of("Europe/Berlin"), 8, 50, 10, 10, null));

    private static AskElement element(ElementKind kind, String body, boolean active, OffsetDateTime due,
            OffsetDateTime start, OffsetDateTime end, boolean allDay, List<String> tags) {
        return new AskElement(UUID.randomUUID(), kind, LifeArea.WORK, "Title", body, "OPEN", active, due, start, end, allDay,
                "Office", null, tags, 1, OffsetDateTime.parse("2026-11-20T10:00:00Z"), OffsetDateTime.parse("2026-11-25T10:00:00Z"));
    }

    @Test
    void givenATaskWithALongText_whenViewedInASearch_thenTheTextIsShortenedAndDatesAreInTheZoneOfTheUser() {
        // given
        var task = element(ElementKind.TASK, "0123456789ABC", true, OffsetDateTime.parse("2026-12-01T23:30:00Z"), null, null,
                false, List.of("tax"));

        // when
        var view = converter.toView(new ElementHit(task, "Move"), true, NOW);

        // then
        assertThat(view.kind()).isEqualTo(ElementKindDto.TASK);
        assertThat(view.text()).isEqualTo("0123456789…");
        assertThat(view.textShortened()).isTrue();
        assertThat(view.current()).isTrue();
        assertThat(view.due()).isEqualTo("2026-12-02T00:30:00+01:00");
        assertThat(view.created()).isEqualTo("2026-11-20T11:00:00+01:00");
        assertThat(view.project()).isEqualTo("Move");
        assertThat(view.tags()).containsExactly("tax");
        assertThat(view.end()).isNull();
        assertThat(view.allDay()).isNull();
    }

    @Test
    void givenALongText_whenViewedInFull_thenItIsNotShortened() {
        // given
        var note = element(ElementKind.NOTE, "0123456789ABC", true, null, null, null, false, List.of());

        // when
        var shortened = converter.toView(new ElementHit(note, null), true, NOW);
        var full = converter.toView(new ElementHit(note, null), false, NOW);
        var short10 = converter.toView(new ElementHit(element(ElementKind.NOTE, "0123456789", true, null, null, null, false,
                List.of()), null), true, NOW);
        var none = converter.toView(new ElementHit(element(ElementKind.NOTE, null, true, null, null, null, false, List.of()), null),
                true, NOW);

        // then
        assertThat(shortened.textShortened()).isTrue();
        assertThat(full.text()).isEqualTo("0123456789ABC");
        assertThat(full.textShortened()).isNull();
        assertThat(full.tags()).isNull();
        assertThat(short10.textShortened()).isNull();
        assertThat(none.text()).isNull();
    }

    @Test
    void givenAppointments_whenViewed_thenTheyAreCurrentUntilTheirEnd() {
        // given
        var running = element(ElementKind.APPOINTMENT, null, true, null, NOW.minusHours(1), NOW.plusHours(1), false, List.of());
        var over = element(ElementKind.APPOINTMENT, null, true, null, NOW.minusHours(2), NOW.minusHours(1), false, List.of());
        var allDay = element(ElementKind.APPOINTMENT, null, true, null, NOW.minusHours(1), NOW.plusHours(13), true, List.of());
        var cancelled = element(ElementKind.APPOINTMENT, null, false, null, NOW, NOW.plusHours(1), false, List.of());

        // when / then
        assertThat(converter.toView(new ElementHit(running, null), true, NOW).current()).isTrue();
        assertThat(converter.toView(new ElementHit(running, null), true, NOW).end()).isNotNull();
        assertThat(converter.toView(new ElementHit(running, null), true, NOW).allDay()).isFalse();
        assertThat(converter.toView(new ElementHit(over, null), true, NOW).current()).isFalse();
        assertThat(converter.toView(new ElementHit(allDay, null), true, NOW).end()).isNull();
        assertThat(converter.toView(new ElementHit(allDay, null), true, NOW).allDay()).isTrue();
        assertThat(converter.toView(new ElementHit(cancelled, null), true, NOW).current()).isFalse();
    }

    @Test
    void givenAnAreaDto_whenConverting_thenTheEntityAreaAndTheZoneAreKnown() {
        // when / then
        assertThat(converter.toArea(LifeAreaDto.PERSONAL)).isEqualTo(LifeArea.PERSONAL);
        assertThat(converter.zone()).isEqualTo(ZoneId.of("Europe/Berlin"));
    }
}
