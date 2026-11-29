package de.kirchrath.andy.kafka.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import de.kirchrath.andy.kafka.config.SourceProperties;
import de.kirchrath.andy.kafka.converter.ClusterConverter;
import de.kirchrath.andy.kafka.data.entity.Cluster;
import de.kirchrath.andy.kafka.data.entity.ClusterStatus;
import de.kirchrath.andy.kafka.data.entity.LifeArea;
import de.kirchrath.andy.kafka.data.repository.ClusterRepository;
import de.kirchrath.andy.kafka.dto.KafkaAlertEventDto;
import de.kirchrath.andy.kafka.exception.ClusterNotFoundException;
import de.kirchrath.andy.kafka.outbound.ClusterClient;
import de.kirchrath.andy.kafka.outbound.KafkaAlertPublisher;
import de.kirchrath.andy.kafka.outbound.PolledMessage;

class ClusterDomainServiceTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-11-29T12:00:00+01:00");

    private final SourceProperties properties = new SourceProperties(
            Duration.ofSeconds(1), Duration.ofSeconds(1), 100,
            Map.of("partner", new SourceProperties.Cluster("kafka.partner.test:9092", LifeArea.WORK, null, null)));
    private final ClusterRepository repository = mock(ClusterRepository.class);
    private final ClusterClient client = mock(ClusterClient.class);
    private final KafkaAlertPublisher publisher = mock(KafkaAlertPublisher.class);
    private final TimeProvider timeProvider = new TimeProvider() {
        @Override
        public OffsetDateTime now() {
            return NOW;
        }
    };
    private final ClusterDomainService service = new ClusterDomainService(
            properties, repository, client, publisher, new ClusterConverter(properties), timeProvider);

    private Cluster stored(boolean enabled) {
        var cluster = Cluster.builder().name("partner").enabled(enabled).status(ClusterStatus.OK).build();
        when(repository.findByName("partner")).thenReturn(Optional.of(cluster));
        when(repository.save(any(Cluster.class))).thenAnswer(call -> call.getArgument(0));
        return cluster;
    }

    private PolledMessage message(long offset) {
        return new PolledMessage("orders_dlt", 0, offset, Instant.parse("2026-11-29T10:00:00Z"), null, "x", null, null, null);
    }

    @Test
    void thatPollingMessagesShouldResultIntoPublishedAlertsAndACommit() {
        // given
        stored(true);
        when(client.poll("partner", properties.clusters().get("partner"))).thenReturn(List.of(message(0), message(1)));

        // when
        service.poll("partner");

        // then
        verify(publisher, org.mockito.Mockito.times(2)).publish(any(KafkaAlertEventDto.class));
        verify(client).commit("partner");
        var saved = ArgumentCaptor.forClass(Cluster.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().status()).isEqualTo(ClusterStatus.OK);
        assertThat(saved.getValue().lastPolledDate()).isEqualTo(NOW);
    }

    @Test
    void thatAnUnchangedAndRecentlyPolledClusterShouldResultIntoNoWrite() {
        // given
        var cluster = Cluster.builder().name("partner").enabled(true).status(ClusterStatus.OK)
                .lastPolledDate(NOW.minusSeconds(5)).build();
        when(repository.findByName("partner")).thenReturn(Optional.of(cluster));
        when(client.poll("partner", properties.clusters().get("partner"))).thenReturn(List.of());

        // when
        service.poll("partner");

        // then
        verify(repository, never()).save(any(Cluster.class));
    }

    @Test
    void thatAnUnchangedButOldPolledClusterShouldResultIntoANewPolledDate() {
        // given
        var cluster = Cluster.builder().name("partner").enabled(true).status(ClusterStatus.OK)
                .lastPolledDate(NOW.minusSeconds(60)).build();
        when(repository.findByName("partner")).thenReturn(Optional.of(cluster));
        when(repository.save(any(Cluster.class))).thenAnswer(call -> call.getArgument(0));
        when(client.poll("partner", properties.clusters().get("partner"))).thenReturn(List.of());

        // when
        service.poll("partner");

        // then
        var saved = ArgumentCaptor.forClass(Cluster.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().lastPolledDate()).isEqualTo(NOW);
    }

    @Test
    void thatAChangedErrorShouldResultIntoAWriteEvenIfPolledRecently() {
        // given
        var cluster = Cluster.builder().name("partner").enabled(true).status(ClusterStatus.FAILED).failures(1)
                .lastError("down").lastPolledDate(NOW.minusSeconds(1)).build();
        when(repository.findByName("partner")).thenReturn(Optional.of(cluster));
        when(repository.save(any(Cluster.class))).thenAnswer(call -> call.getArgument(0));
        when(client.poll("partner", properties.clusters().get("partner"))).thenReturn(List.of());

        // when
        service.poll("partner");

        // then
        var saved = ArgumentCaptor.forClass(Cluster.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().status()).isEqualTo(ClusterStatus.OK);
        assertThat(saved.getValue().lastError()).isNull();
    }

    @Test
    void thatAnotherFailureOfAFailedClusterShouldResultIntoAWriteWithMoreFailures() {
        // given
        var cluster = Cluster.builder().name("partner").enabled(true).status(ClusterStatus.FAILED).failures(1)
                .lastError("down").lastPolledDate(NOW.minusSeconds(1)).build();
        when(repository.findByName("partner")).thenReturn(Optional.of(cluster));
        when(repository.save(any(Cluster.class))).thenAnswer(call -> call.getArgument(0));
        when(client.poll("partner", properties.clusters().get("partner"))).thenThrow(new IllegalStateException("down"));

        // when
        service.poll("partner");

        // then
        var saved = ArgumentCaptor.forClass(Cluster.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().failures()).isEqualTo(2);
    }

    @Test
    void thatAnErrorTextWithoutFailuresShouldResultIntoAWriteThatClearsIt() {
        // given
        var cluster = Cluster.builder().name("partner").enabled(true).status(ClusterStatus.OK).failures(0)
                .lastError("old").lastPolledDate(NOW.minusSeconds(1)).build();
        when(repository.findByName("partner")).thenReturn(Optional.of(cluster));
        when(repository.save(any(Cluster.class))).thenAnswer(call -> call.getArgument(0));
        when(client.poll("partner", properties.clusters().get("partner"))).thenReturn(List.of());

        // when
        service.poll("partner");

        // then
        var saved = ArgumentCaptor.forClass(Cluster.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().lastError()).isNull();
    }

    @Test
    void thatPollingWithoutMessagesShouldResultIntoNoAlertButACommit() {
        // given
        stored(true);
        when(client.poll("partner", properties.clusters().get("partner"))).thenReturn(List.of());

        // when
        service.poll("partner");

        // then
        verify(client).commit("partner");
        verify(publisher, never()).publish(any());
    }

    @Test
    void thatADisabledClusterShouldResultIntoNoPollAndAClosedConsumer() {
        // given
        stored(false);

        // when
        service.poll("partner");

        // then
        verify(client).close("partner");
        verify(client, never()).poll(any(), any());
    }

    @Test
    void thatAFailingPublishShouldResultIntoAFailedClusterWithoutCommit() {
        // given
        stored(true);
        when(client.poll("partner", properties.clusters().get("partner"))).thenReturn(List.of(message(0)));
        doThrow(new IllegalStateException(new RuntimeException("Kafka is down"))).when(publisher).publish(any());

        // when
        service.poll("partner");

        // then
        verify(client, never()).commit("partner");
        verify(client).close("partner");
        var saved = ArgumentCaptor.forClass(Cluster.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().status()).isEqualTo(ClusterStatus.FAILED);
        assertThat(saved.getValue().failures()).isEqualTo(1);
        assertThat(saved.getValue().lastError()).isEqualTo("Kafka is down");
    }

    @Test
    void thatAFailureWithoutMessageShouldResultIntoTheNameOfItsClass() {
        // given
        stored(true);
        when(client.poll("partner", properties.clusters().get("partner"))).thenThrow(new IllegalStateException());

        // when
        service.poll("partner");

        // then
        var saved = ArgumentCaptor.forClass(Cluster.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().lastError()).isEqualTo("IllegalStateException");
    }

    @Test
    void thatANewClusterShouldResultIntoAnEnabledStoredCluster() {
        // given
        when(repository.findByName("partner")).thenReturn(Optional.empty());
        when(repository.save(any(Cluster.class))).thenAnswer(call -> call.getArgument(0));

        // when
        var list = service.listClusters();

        // then
        assertThat(list.items()).singleElement().satisfies(cluster -> {
            assertThat(cluster.name()).isEqualTo("partner");
            assertThat(cluster.enabled()).isTrue();
        });
    }

    @Test
    void thatChangingTheEnabledStateShouldResultIntoTheSavedState() {
        // given
        stored(true);

        // when
        var disabled = service.changeEnabled("partner", false);
        var enabled = service.changeEnabled("partner", true);

        // then
        assertThat(disabled.enabled()).isFalse();
        assertThat(enabled.enabled()).isTrue();
        verifyNoInteractions(client);
    }

    @Test
    void thatAnUnknownClusterShouldResultIntoAnException() {
        // when / then
        assertThatThrownBy(() -> service.changeEnabled("unknown", true)).isInstanceOf(ClusterNotFoundException.class);
        assertThatThrownBy(() -> service.poll("unknown")).isInstanceOf(ClusterNotFoundException.class);
    }
}
