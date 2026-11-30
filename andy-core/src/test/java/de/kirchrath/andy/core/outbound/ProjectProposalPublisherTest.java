package de.kirchrath.andy.core.outbound;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.core.config.TestProperties;
import de.kirchrath.andy.platform.events.EventPublisher;
import de.kirchrath.andy.core.dto.AuditDto;
import de.kirchrath.andy.core.dto.LifeAreaDto;
import de.kirchrath.andy.core.dto.ProjectProposalDataDto;
import de.kirchrath.andy.core.dto.ProjectProposalEventDto;

class ProjectProposalPublisherTest {

    private final EventPublisher eventPublisher = mock(EventPublisher.class);
    private final ProjectProposalPublisher projectProposalPublisher =
            new ProjectProposalPublisher(eventPublisher, TestProperties.topics());

    @Test
    void thatPublishingAProposalShouldResultIntoAMessageWithItsIdAsKey() {
        // given
        var id = UUID.fromString("6d1f0a3e-3c4b-4f63-8a3e-1e2f3a4b5c6d");
        var now = OffsetDateTime.parse("2026-11-24T10:00:00+01:00");
        var event = new ProjectProposalEventDto(
                id, new AuditDto(now, now, 0L), new ProjectProposalDataDto("Move", null, LifeAreaDto.PERSONAL));
        // when
        projectProposalPublisher.publish(event);

        // then
        verify(eventPublisher).publish("andy_core_project", id, event);
    }
}
