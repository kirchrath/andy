package de.kirchrath.andy.kafka.converter;

import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.util.UUID;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.kafka.config.SourceProperties;
import de.kirchrath.andy.kafka.data.entity.Cluster;
import de.kirchrath.andy.kafka.data.entity.ClusterStatus;
import de.kirchrath.andy.kafka.data.entity.LifeArea;
import de.kirchrath.andy.kafka.dto.ClusterDto;
import de.kirchrath.andy.kafka.dto.ClusterStatusDto;
import de.kirchrath.andy.kafka.dto.KafkaAlertDataDto;
import de.kirchrath.andy.kafka.dto.KafkaAlertEventDto;
import de.kirchrath.andy.kafka.dto.LifeAreaDto;
import de.kirchrath.andy.kafka.outbound.PolledMessage;

@Component
public class ClusterConverter {

    private final SourceProperties sourceProperties;

    public ClusterConverter(SourceProperties sourceProperties) {
        this.sourceProperties = sourceProperties;
    }

    public ClusterDto toDto(Cluster cluster, SourceProperties.Cluster configured) {
        return new ClusterDto(
                cluster.name(),
                toDto(configured.area()),
                configured.bootstrapServers(),
                configured.topicPattern(),
                cluster.enabled(),
                ClusterStatus.OK == cluster.status() ? ClusterStatusDto.OK : ClusterStatusDto.FAILED,
                cluster.failures(),
                cluster.lastError(),
                cluster.lastPolledDate());
    }

    /** The same message always gets the same id, so a message that is read twice is one alert. */
    public KafkaAlertEventDto toEvent(String clusterName, SourceProperties.Cluster configured, PolledMessage message) {
        var key = clusterName + "\n" + message.topic() + "\n" + message.partition() + "\n" + message.offset();
        var value = message.value() == null ? "" : message.value();
        var truncated = value.length() > sourceProperties.maxValueLength();
        return new KafkaAlertEventDto(
                UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)),
                new KafkaAlertDataDto(
                        clusterName,
                        toDto(configured.area()),
                        message.topic(),
                        message.originalTopic(),
                        message.partition(),
                        message.offset(),
                        message.timestamp().atZone(ZoneId.systemDefault()).toOffsetDateTime(),
                        message.key(),
                        truncated ? value.substring(0, sourceProperties.maxValueLength()) : value,
                        truncated,
                        message.exceptionClass(),
                        message.exceptionMessage()));
    }

    private LifeAreaDto toDto(LifeArea area) {
        return LifeArea.PERSONAL == area ? LifeAreaDto.PERSONAL : LifeAreaDto.WORK;
    }
}
