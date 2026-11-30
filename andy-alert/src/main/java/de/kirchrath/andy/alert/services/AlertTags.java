package de.kirchrath.andy.alert.services;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.alert.data.entity.Alert;
import de.kirchrath.andy.alert.data.entity.AlertTag;
import de.kirchrath.andy.alert.data.repository.AlertTagRepository;

/**
 * The tags of alerts. They are stored in an own table; the alert carries them as a transient list, which this class fills
 * and replaces. Tags are lowercase, trimmed, have single spaces, are at most {@value #MAX_LENGTH} characters long and
 * a alert has at most {@value #MAX_TAGS} of them.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class AlertTags {

    public static final int MAX_TAGS = 20;
    public static final int MAX_LENGTH = 30;

    private final AlertTagRepository alertTagRepository;
    private final JdbcAggregateTemplate aggregateTemplate;

    public AlertTags(AlertTagRepository alertTagRepository, JdbcAggregateTemplate aggregateTemplate) {
        this.alertTagRepository = alertTagRepository;
        this.aggregateTemplate = aggregateTemplate;
    }

    /** Trimmed, lowercase, single spaces, without a leading "#", cut to the maximum length, no duplicates. */
    @Transactional(propagation = Propagation.SUPPORTS)
    public List<String> normalize(List<String> tags) {
        if (tags == null) {
            return List.of();
        }
        return tags.stream()
                .filter(Objects::nonNull)
                .map(tag -> tag.strip().replaceFirst("^#+", "").strip().toLowerCase(Locale.ROOT).replaceAll("\\s+", " "))
                .map(tag -> tag.length() > MAX_LENGTH ? tag.substring(0, MAX_LENGTH).strip() : tag)
                .filter(tag -> !tag.isEmpty())
                .distinct()
                .limit(MAX_TAGS)
                .toList();
    }

    public Alert load(Alert alert) {
        return alert.toBuilder().tags(names(alertTagRepository.findByAlertId(alert.id()))).build();
    }

    /** The alerts with their tags, loaded with one query. */
    public List<Alert> load(List<Alert> alerts) {
        var byId = alertTagRepository.findByAlertIdIn(alerts.stream().map(Alert::id).toList()).stream()
                .collect(Collectors.groupingBy(AlertTag::alertId));
        return alerts.stream()
                .map(alert -> alert.toBuilder().tags(names(byId.getOrDefault(alert.id(), List.of()))).build())
                .toList();
    }

    /** Replaces the tags of the saved alert by the normalized given ones and returns the alert with them. */
    public Alert replace(Alert alert, List<String> tags) {
        var normalized = normalize(tags);
        alertTagRepository.deleteByAlertId(alert.id());
        aggregateTemplate.insertAll(normalized.stream().map(tag -> new AlertTag(null, alert.id(), tag)).toList());
        return alert.toBuilder().tags(normalized.stream().sorted().toList()).build();
    }

    /** The ids of the alerts that have the tag. */
    public Set<UUID> idsOf(String tag) {
        return alertTagRepository.findByTag(normalizeOne(tag)).stream()
                .map(AlertTag::alertId)
                .collect(Collectors.toUnmodifiableSet());
    }

    /** All tags of the given alerts, sorted. */
    public List<String> tagsOf(Collection<UUID> alertIds) {
        return alertTagRepository.findByAlertIdIn(alertIds).stream()
                .map(AlertTag::tag)
                .distinct()
                .sorted(Comparator.naturalOrder())
                .toList();
    }

    private String normalizeOne(String tag) {
        var normalized = normalize(List.of(tag));
        return normalized.isEmpty() ? "" : normalized.getFirst();
    }

    private List<String> names(List<AlertTag> tags) {
        return tags.stream().map(AlertTag::tag).sorted().toList();
    }
}
