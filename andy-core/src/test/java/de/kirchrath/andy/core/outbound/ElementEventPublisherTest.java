package de.kirchrath.andy.core.outbound;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.platform.events.EventPublisher;
import de.kirchrath.andy.core.dto.AuditDto;
import de.kirchrath.andy.core.dto.ElementEventDto;
import de.kirchrath.andy.core.dto.LifeAreaDto;
import de.kirchrath.andy.core.dto.NoteEventDataDto;
import de.kirchrath.andy.core.dto.NoteEventDto;

class ElementEventPublisherTest {

    private final EventPublisher eventPublisher = mock(EventPublisher.class);
    private final ElementEventPublisher elementEventPublisher = new ElementEventPublisher(eventPublisher);

    @Test
    void thatPublishingAnEventShouldResultIntoAMessageKeyedByTheEventId() {
        // given
        var id = UUID.fromString("6d1f0a3e-3c4b-4f63-8a3e-1e2f3a4b5c6d");
        var now = OffsetDateTime.parse("2026-11-24T10:00:00+01:00");
        var event = new NoteEventDto(id, new AuditDto(now, now, 0L), LifeAreaDto.PERSONAL, null, null, new NoteEventDataDto("Minutes", "Budget approved", List.of()));
        // when
        elementEventPublisher.publish("andy_core_note", event);

        // then
        verify(eventPublisher).publish("andy_core_note", id, event);
    }
}
