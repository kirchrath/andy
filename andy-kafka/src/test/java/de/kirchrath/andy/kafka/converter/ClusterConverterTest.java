package de.kirchrath.andy.kafka.converter;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.kafka.config.SourceProperties;
import de.kirchrath.andy.kafka.data.entity.Cluster;
import de.kirchrath.andy.kafka.data.entity.ClusterStatus;
import de.kirchrath.andy.kafka.data.entity.LifeArea;
import de.kirchrath.andy.kafka.dto.ClusterStatusDto;
import de.kirchrath.andy.kafka.dto.LifeAreaDto;
import de.kirchrath.andy.kafka.outbound.PolledMessage;

class ClusterConverterTest {

    private final ClusterConverter converter = converter(100);
    private static ClusterConverter converter(int maxValueLength) {
        return new ClusterConverter(
                new SourceProperties(Duration.ofSeconds(1), Duration.ofSeconds(1), maxValueLength, Map.of()));
    }

    private final SourceProperties.Cluster work =
            new SourceProperties.Cluster("kafka.partner.test:9092", LifeArea.WORK, null, null);
    private final SourceProperties.Cluster personal =
            new SourceProperties.Cluster("kafka.home.test:9092", LifeArea.PERSONAL, "errors-.*", null);

    @Test
    void thatAMessageShouldResultIntoAnEventWithAFixedId() {
        // given
        var message = new PolledMessage("orders_dlt", 2, 17, Instant.parse("2026-11-29T10:00:00Z"), "42",
                "{\"order\":1}", "orders", "java.lang.IllegalStateException", "No stock");

        // when
        var event = converter.toEvent("partner", work, message);

        // then
        assertThat(event.id()).isEqualTo(converter.toEvent("partner", work, message).id());
        assertThat(event.id()).isNotEqualTo(converter.toEvent("other", work, message).id());
        assertThat(event.data().cluster()).isEqualTo("partner");
        assertThat(event.data().area()).isEqualTo(LifeAreaDto.WORK);
        assertThat(event.data().topic()).isEqualTo("orders_dlt");
        assertThat(event.data().originalTopic()).isEqualTo("orders");
        assertThat(event.data().partition()).isEqualTo(2);
        assertThat(event.data().offset()).isEqualTo(17);
        assertThat(event.data().timestamp().toInstant()).isEqualTo(Instant.parse("2026-11-29T10:00:00Z"));
        assertThat(event.data().key()).isEqualTo("42");
        assertThat(event.data().value()).isEqualTo("{\"order\":1}");
        assertThat(event.data().valueTruncated()).isFalse();
        assertThat(event.data().exceptionClass()).isEqualTo("java.lang.IllegalStateException");
        assertThat(event.data().exceptionMessage()).isEqualTo("No stock");
    }

    @Test
    void thatALongOrMissingValueShouldResultIntoACutOrEmptyValue() {
        // given
        var instant = Instant.parse("2026-11-29T10:00:00Z");

        // when
        var cut = converter(10).toEvent("home", personal,
                new PolledMessage("errors-1", 0, 0, instant, null, "12345678901234", null, null, null));
        var empty = converter.toEvent("home", personal,
                new PolledMessage("errors-1", 0, 1, instant, null, null, null, null, null));

        // then
        assertThat(cut.data().value()).isEqualTo("1234567890");
        assertThat(cut.data().valueTruncated()).isTrue();
        assertThat(cut.data().area()).isEqualTo(LifeAreaDto.PERSONAL);
        assertThat(empty.data().value()).isEmpty();
        assertThat(empty.data().valueTruncated()).isFalse();
    }

    @Test
    void thatAClusterShouldResultIntoItsConfigurationAndState() {
        // given
        var ok = Cluster.builder().name("partner").enabled(true).status(ClusterStatus.OK).build();
        var failed = Cluster.builder().name("home").enabled(false).status(ClusterStatus.FAILED).failures(3)
                .lastError("down").build();

        // when
        var okDto = converter.toDto(ok, work);
        var failedDto = converter.toDto(failed, personal);

        // then
        assertThat(okDto.name()).isEqualTo("partner");
        assertThat(okDto.area()).isEqualTo(LifeAreaDto.WORK);
        assertThat(okDto.bootstrapServers()).isEqualTo("kafka.partner.test:9092");
        assertThat(okDto.topicPattern()).isEqualTo(SourceProperties.DEFAULT_TOPIC_PATTERN);
        assertThat(okDto.enabled()).isTrue();
        assertThat(okDto.status()).isEqualTo(ClusterStatusDto.OK);
        assertThat(failedDto.status()).isEqualTo(ClusterStatusDto.FAILED);
        assertThat(failedDto.failures()).isEqualTo(3);
        assertThat(failedDto.lastError()).isEqualTo("down");
        assertThat(failedDto.topicPattern()).isEqualTo("errors-.*");
        assertThat(failedDto.enabled()).isFalse();
    }
}
