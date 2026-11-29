package de.kirchrath.andy.kafka.services;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.kafka.config.SourceProperties;
import de.kirchrath.andy.kafka.converter.ClusterConverter;
import de.kirchrath.andy.kafka.data.entity.Cluster;
import de.kirchrath.andy.kafka.data.entity.ClusterStatus;
import de.kirchrath.andy.kafka.data.repository.ClusterRepository;
import de.kirchrath.andy.kafka.dto.ClusterDto;
import de.kirchrath.andy.kafka.dto.ClusterListDto;
import de.kirchrath.andy.kafka.exception.ClusterNotFoundException;
import de.kirchrath.andy.kafka.outbound.ClusterClient;
import de.kirchrath.andy.kafka.outbound.KafkaAlertPublisher;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@Transactional
public class ClusterDomainService {

    private static final Duration POLLED_DATE_REFRESH = Duration.ofSeconds(30);

    private final SourceProperties sourceProperties;
    private final ClusterRepository clusterRepository;
    private final ClusterClient clusterClient;
    private final KafkaAlertPublisher alertPublisher;
    private final ClusterConverter clusterConverter;
    private final TimeProvider timeProvider;

    public ClusterDomainService(
            SourceProperties sourceProperties,
            ClusterRepository clusterRepository,
            ClusterClient clusterClient,
            KafkaAlertPublisher alertPublisher,
            ClusterConverter clusterConverter,
            TimeProvider timeProvider) {
        this.sourceProperties = sourceProperties;
        this.clusterRepository = clusterRepository;
        this.clusterClient = clusterClient;
        this.alertPublisher = alertPublisher;
        this.clusterConverter = clusterConverter;
        this.timeProvider = timeProvider;
    }

    public ClusterListDto listClusters() {
        return new ClusterListDto(findClusterNames().stream().map(this::toDto).toList());
    }

    @Transactional(readOnly = true)
    public List<String> findClusterNames() {
        return sourceProperties.clusters().keySet().stream().sorted().toList();
    }

    /**
     * A disabled cluster is not read; it continues after its last commit when it is enabled again. Its consumer is closed
     * by the next poll: a Kafka consumer must only be used by one thread, and this one is not the thread of the poll.
     */
    public ClusterDto changeEnabled(String name, boolean enabled) {
        configured(name);
        var cluster = cluster(name);
        return toDto(clusterRepository.save(cluster.toBuilder().enabled(enabled).build()));
    }

    /**
     * Turns the new messages of the cluster into alerts: each is published, then the read position is committed. A
     * failure leaves the position, so the messages are read and published again later (the alert is not created twice).
     */
    public void poll(String name) {
        var configured = configured(name);
        var stored = cluster(name);
        var cluster = stored;
        if (!cluster.enabled()) {
            clusterClient.close(name);
            return;
        }
        try {
            var messages = clusterClient.poll(name, configured);
            messages.forEach(message -> alertPublisher.publish(clusterConverter.toEvent(name, configured, message)));
            // Committed even without messages: the position of a new consumer is then kept while the cluster is disabled.
            clusterClient.commit(name);
            log.debug("Published {} message(s) of cluster {}", messages.size(), name);
            cluster = cluster.toBuilder().status(ClusterStatus.OK).failures(0).lastError(null).build();
        } catch (RuntimeException exception) {
            log.warn("Polling cluster {} failed", name, exception);
            clusterClient.close(name);
            cluster = cluster.toBuilder()
                    .status(ClusterStatus.FAILED)
                    .failures(cluster.failures() + 1)
                    .lastError(rootMessage(exception))
                    .build();
        }
        saveIfChanged(stored, cluster);
    }

    /**
     * The state is written when it changed or now and then for the time of the last poll, not at every poll: this
     * keeps the row free for the switch of the frontend (both change it with an optimistic lock).
     */
    private void saveIfChanged(Cluster stored, Cluster polled) {
        var now = timeProvider.now();
        var unchanged = stored.status() == polled.status()
                && stored.failures() == polled.failures()
                && Objects.equals(stored.lastError(), polled.lastError());
        var recent = stored.lastPolledDate() != null
                && stored.lastPolledDate().plus(POLLED_DATE_REFRESH).isAfter(now);
        if (!unchanged || !recent) {
            clusterRepository.save(polled.toBuilder().lastPolledDate(now).build());
        }
    }

    private SourceProperties.Cluster configured(String name) {
        var configured = sourceProperties.clusters().get(name);
        if (configured == null) {
            throw new ClusterNotFoundException(name);
        }
        return configured;
    }

    /** The state of a configured cluster; a cluster that is configured for the first time is enabled. */
    private Cluster cluster(String name) {
        return clusterRepository.findByName(name)
                .orElseGet(() -> clusterRepository.save(Cluster.builder()
                        .name(name)
                        .enabled(true)
                        .status(ClusterStatus.OK)
                        .build()));
    }

    private ClusterDto toDto(String name) {
        return toDto(cluster(name));
    }

    private ClusterDto toDto(Cluster cluster) {
        return clusterConverter.toDto(cluster, configured(cluster.name()));
    }

    private String rootMessage(Throwable exception) {
        var root = exception;
        while (root.getCause() != null) {
            root = root.getCause();
        }
        return root.getMessage() == null ? root.getClass().getSimpleName() : root.getMessage();
    }
}
