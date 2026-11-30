package de.kirchrath.andy.platform.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

class KafkaEventPublisherTest {

    @SuppressWarnings("unchecked")
    private final KafkaTemplate<UUID, Object> kafkaTemplate = mock(KafkaTemplate.class);
    private final KafkaEventPublisher publisher = new KafkaEventPublisher(kafkaTemplate);

    @Test
    void thatPublishingAnEventShouldResultIntoItSentToTheTopicWithTheKey() {
        // given
        var key = UUID.randomUUID();
        var event = new Object();
        when(kafkaTemplate.send("andy_task_task", key, event))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));

        // when
        publisher.publish("andy_task_task", key, event);

        // then
        verify(kafkaTemplate).send("andy_task_task", key, event);
    }

    @Test
    void thatAFailingSendShouldResultIntoAnExceptionForTheCaller() {
        // given
        var key = UUID.randomUUID();
        var event = new Object();
        when(kafkaTemplate.send("andy_task_task", key, event))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("broker down")));

        // when / then
        assertThatThrownBy(() -> publisher.publish("andy_task_task", key, event))
                .isInstanceOf(CompletionException.class)
                .hasRootCauseMessage("broker down");
        assertThat(kafkaTemplate).isNotNull();
    }
}
