package de.kirchrath.andy.kafka.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.MockConsumer;
import org.apache.kafka.common.KafkaException;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.Test;

import de.kirchrath.andy.kafka.config.SourceProperties;
import de.kirchrath.andy.kafka.exception.ClusterPollException;

class ClusterClientTest {

    private static final TopicPartition PARTITION = new TopicPartition("orders_dlt", 0);

    private final List<Map<String, Object>> created = new ArrayList<>();
    private final SourceProperties sourceProperties =
            new SourceProperties(Duration.ofSeconds(1), Duration.ofMillis(10), 100, Map.of());
    private final SourceProperties.Cluster cluster = new SourceProperties.Cluster(
            "kafka.partner.test:9092", de.kirchrath.andy.kafka.data.entity.LifeArea.WORK, null,
            Map.of("security.protocol", "SASL_SSL"));

    @SuppressWarnings("unchecked")
    private Consumer<byte[], byte[]> mockConsumer() {
        Consumer<byte[], byte[]> consumer = mock(Consumer.class);
        when(consumer.poll(any(Duration.class))).thenReturn(ConsumerRecords.empty());
        return consumer;
    }

    private ClusterClient client(Consumer<byte[], byte[]> consumer) {
        return new ClusterClient(properties -> {
            created.add(properties);
            return consumer;
        }, sourceProperties);
    }

    @Test
    void thatPollingShouldResultIntoTheMessagesWithTheirDeadLetterHeaders() {
        // given
        var consumer = new MockConsumer<byte[], byte[]>("latest");
        consumer.schedulePollTask(() -> {
            consumer.rebalance(List.of(PARTITION));
            consumer.updateBeginningOffsets(Map.of(PARTITION, 0L));
            consumer.updateEndOffsets(Map.of(PARTITION, 0L));
            var withHeaders = record(0, "42", "{\"order\":1}");
            withHeaders.headers().add("kafka_dlt-original-topic", "orders".getBytes(StandardCharsets.UTF_8));
            withHeaders.headers().add("kafka_dlt-exception-fqcn", "java.lang.IllegalStateException".getBytes(StandardCharsets.UTF_8));
            withHeaders.headers().add("kafka_dlt-exception-message", "No stock".getBytes(StandardCharsets.UTF_8));
            consumer.addRecord(withHeaders);
            consumer.addRecord(record(1, null, null));
        });
        var client = client(consumer);

        // when
        var messages = client.poll("partner", cluster);

        // then
        assertThat(messages).hasSize(2);
        var first = messages.get(0);
        assertThat(first.topic()).isEqualTo("orders_dlt");
        assertThat(first.partition()).isZero();
        assertThat(first.offset()).isZero();
        assertThat(first.key()).isEqualTo("42");
        assertThat(first.value()).isEqualTo("{\"order\":1}");
        assertThat(first.originalTopic()).isEqualTo("orders");
        assertThat(first.exceptionClass()).isEqualTo("java.lang.IllegalStateException");
        assertThat(first.exceptionMessage()).isEqualTo("No stock");
        var second = messages.get(1);
        assertThat(second.key()).isNull();
        assertThat(second.value()).isNull();
        assertThat(second.originalTopic()).isNull();
        assertThat(created).singleElement().satisfies(properties -> {
            assertThat(properties).containsEntry(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, "kafka.partner.test:9092")
                    .containsEntry(ConsumerConfig.GROUP_ID_CONFIG, "andy-kafka")
                    .containsEntry(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false)
                    .containsEntry(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest")
                    .containsEntry("security.protocol", "SASL_SSL");
        });
    }

    @Test
    void thatPollingTwiceShouldResultIntoTheSameConsumerAndTheDeadLetterPattern() {
        // given
        var consumer = mockConsumer();
        var client = client(consumer);

        // when
        client.poll("partner", cluster);
        client.poll("partner", cluster);

        // then
        assertThat(created).hasSize(1);
        var pattern = org.mockito.ArgumentCaptor.forClass(Pattern.class);
        verify(consumer).subscribe(pattern.capture());
        assertThat(pattern.getValue().matcher("orders_dlt").matches()).isTrue();
        assertThat(pattern.getValue().matcher("orders").matches()).isFalse();
    }

    @Test
    void thatAFailingPollShouldResultIntoAnExceptionAndANewConsumerNextTime() {
        // given
        var consumer = mockConsumer();
        when(consumer.poll(any(Duration.class))).thenThrow(new KafkaException("down"));
        var client = client(consumer);

        // when / then
        assertThatThrownBy(() -> client.poll("partner", cluster))
                .isInstanceOf(ClusterPollException.class)
                .hasCauseInstanceOf(KafkaException.class);
        verify(consumer).close(Duration.ZERO);
        assertThatThrownBy(() -> client.poll("partner", cluster)).isInstanceOf(ClusterPollException.class);
        assertThat(created).hasSize(2);
    }

    @Test
    void thatCommittingShouldCommitTheConsumerOfTheClusterOnly() {
        // given
        var consumer = mockConsumer();
        var client = client(consumer);
        client.commit("partner");
        client.poll("partner", cluster);

        // when
        client.commit("partner");

        // then
        verify(consumer).commitSync();
    }

    @Test
    void thatAFailingCommitShouldResultIntoAnExceptionAndAClosedConsumer() {
        // given
        var consumer = mockConsumer();
        doThrow(new KafkaException("down")).when(consumer).commitSync();
        var client = client(consumer);
        client.poll("partner", cluster);

        // when / then
        assertThatThrownBy(() -> client.commit("partner")).isInstanceOf(ClusterPollException.class);
        verify(consumer).close(Duration.ZERO);
    }

    @Test
    void thatClosingShouldCloseTheConsumerOnceAndIgnoreFailuresAndUnknownClusters() {
        // given
        var consumer = mockConsumer();
        doThrow(new KafkaException("broken")).when(consumer).close(Duration.ZERO);
        var client = client(consumer);
        client.poll("partner", cluster);

        // when
        client.close("partner");
        client.close("partner");
        client.close("unknown");

        // then
        verify(consumer).close(Duration.ZERO);
        verify(consumer, never()).commitSync();
    }

    private ConsumerRecord<byte[], byte[]> record(long offset, String key, String value) {
        return new ConsumerRecord<>(
                PARTITION.topic(), PARTITION.partition(), offset,
                key == null ? null : key.getBytes(StandardCharsets.UTF_8),
                value == null ? null : value.getBytes(StandardCharsets.UTF_8));
    }
}
