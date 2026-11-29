package de.kirchrath.andy.core.outbound;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import de.kirchrath.andy.core.config.TestProperties;
import de.kirchrath.andy.core.dto.AuditDto;
import de.kirchrath.andy.core.dto.LifeAreaDto;
import de.kirchrath.andy.core.dto.ProjectProposalDataDto;
import de.kirchrath.andy.core.dto.ProjectProposalEventDto;

class ProjectProposalPublisherTest {

    @SuppressWarnings("unchecked")
    private final KafkaTemplate<UUID, ProjectProposalEventDto> kafkaTemplate = mock(KafkaTemplate.class);
    private final ProjectProposalPublisher projectProposalPublisher =
            new ProjectProposalPublisher(kafkaTemplate, TestProperties.topics());

    @Test
    @SuppressWarnings("unchecked")
    void thatPublishingAProposalShouldResultIntoAMessageWithItsIdAsKey() {
        // given
        var id = UUID.fromString("6d1f0a3e-3c4b-4f63-8a3e-1e2f3a4b5c6d");
        var now = OffsetDateTime.parse("2026-11-24T10:00:00+01:00");
        var event = new ProjectProposalEventDto(
                id, new AuditDto(now, now, 0L), new ProjectProposalDataDto("Move", null, LifeAreaDto.PERSONAL));
        when(kafkaTemplate.send("andy_core_project", id, event))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));

        // when
        projectProposalPublisher.publish(event);

        // then
        verify(kafkaTemplate).send("andy_core_project", id, event);
    }
}
