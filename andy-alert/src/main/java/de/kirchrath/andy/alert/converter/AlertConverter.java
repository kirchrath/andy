package de.kirchrath.andy.alert.converter;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.alert.data.entity.Alert;
import de.kirchrath.andy.alert.data.entity.AlertSeverity;
import de.kirchrath.andy.alert.data.entity.AlertSource;
import de.kirchrath.andy.alert.data.entity.AlertStatus;
import de.kirchrath.andy.alert.data.entity.LifeArea;
import de.kirchrath.andy.alert.data.entity.OriginSource;
import de.kirchrath.andy.alert.dto.AlertDto;
import de.kirchrath.andy.alert.dto.AlertEventDto;
import de.kirchrath.andy.alert.dto.AlertListItemDto;
import de.kirchrath.andy.alert.dto.AlertStatusDto;
import de.kirchrath.andy.alert.dto.LifeAreaDto;
import de.kirchrath.andy.alert.dto.core.AlertEventDataDto;
import de.kirchrath.andy.alert.dto.kafka.KafkaAlertDataDto;
import de.kirchrath.andy.alert.dto.kafka.KafkaAlertEventDto;

@Component
public class AlertConverter {

    /** Most severe first: the list is sorted ascending by this rank. */
    private static final Map<AlertSeverity, Integer> SEVERITY_RANKS =
            Map.of(AlertSeverity.CRITICAL, 0, AlertSeverity.WARNING, 1, AlertSeverity.INFO, 2);

    /** A message in a dead letter topic is a failed processing, but there can be many: not the most severe. */
    private static final AlertSeverity KAFKA_SEVERITY = AlertSeverity.WARNING;

    private final AlertMapper alertMapper;

    public AlertConverter(AlertMapper alertMapper) {
        this.alertMapper = alertMapper;
    }

    /** A new, open alert from an alert event of andy-core. */
    public Alert fromCore(de.kirchrath.andy.alert.dto.core.AlertEventDto event, UUID projectId) {
        var origin = event.getOrigin();
        return applyCore(Alert.builder()
                .projectId(projectId)
                .source(AlertSource.CORE)
                .sourceId(event.getId())
                .originSource(origin == null ? null : alertMapper.toEntity(origin.getSource()))
                .originFrom(origin == null ? null : origin.getFrom())
                .originSubject(origin == null ? null : origin.getSubject())
                .area(alertMapper.toEntity(event.getArea()))
                .status(AlertStatus.OPEN)
                .build(), event);
    }

    /** The content of a newer alert event of andy-core; status, origin, audit and project stay. */
    public Alert applyCore(Alert alert, de.kirchrath.andy.alert.dto.core.AlertEventDto event) {
        AlertEventDataDto data = event.getData();
        var severity = alertMapper.toEntity(data.getSeverity());
        return alert.toBuilder()
                .title(data.getTitle())
                .message(data.getMessage())
                .severity(severity)
                .severityRank(SEVERITY_RANKS.get(severity))
                .affectedSystem(data.getAffectedSystem())
                .build();
    }

    /**
     * A new, open alert from a message of a foreign dead letter topic: titled with the topic, with the error and the
     * (cut) content of the message as text. The cluster is the affected system and, with the topic, the origin.
     */
    public Alert fromKafka(KafkaAlertEventDto event) {
        var data = event.getData();
        return Alert.builder()
                .source(AlertSource.KAFKA)
                .sourceId(event.getId())
                .area(alertMapper.toEntity(data.getArea()))
                .originSource(OriginSource.KAFKA)
                .originFrom(data.getCluster())
                .originSubject(data.getTopic())
                .title(data.getTopic())
                .message(kafkaMessage(data))
                .severity(KAFKA_SEVERITY)
                .severityRank(SEVERITY_RANKS.get(KAFKA_SEVERITY))
                .affectedSystem(data.getCluster())
                .status(AlertStatus.OPEN)
                .build();
    }

    private String kafkaMessage(KafkaAlertDataDto data) {
        var lines = new ArrayList<String>();
        if (data.getExceptionMessage() != null) {
            lines.add(data.getExceptionClass() == null
                    ? data.getExceptionMessage()
                    : data.getExceptionClass() + ": " + data.getExceptionMessage());
        } else if (data.getExceptionClass() != null) {
            lines.add(data.getExceptionClass());
        }
        if (data.getOriginalTopic() != null) {
            lines.add("Topic: " + data.getOriginalTopic());
        }
        lines.add(data.getValue() + (data.getValueTruncated() ? " …" : ""));
        return String.join("\n", lines);
    }

    public AlertDto toDto(Alert alert) {
        return alertMapper.toDto(alert);
    }

    public AlertEventDto toEventDto(Alert alert) {
        return alertMapper.toEventDto(alert);
    }

    public AlertListItemDto toListItemDto(Alert alert) {
        return alertMapper.toListItemDto(alert);
    }

    public List<AlertStatus> toEntities(List<AlertStatusDto> statuses) {
        return statuses.stream().map(alertMapper::toEntity).toList();
    }

    /** The given areas, or all areas without any. */
    public Set<LifeArea> toAreas(List<LifeAreaDto> areas) {
        return areas.isEmpty()
                ? Set.of(LifeArea.values())
                : areas.stream().map(alertMapper::toEntity).collect(Collectors.toUnmodifiableSet());
    }
}
