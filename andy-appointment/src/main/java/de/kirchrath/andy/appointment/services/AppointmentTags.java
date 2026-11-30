package de.kirchrath.andy.appointment.services;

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

import de.kirchrath.andy.appointment.data.entity.Appointment;
import de.kirchrath.andy.appointment.data.entity.AppointmentTag;
import de.kirchrath.andy.appointment.data.repository.AppointmentTagRepository;

/**
 * The tags of appointments. They are stored in an own table; the appointment carries them as a transient list, which this class fills
 * and replaces. Tags are lowercase, trimmed, have single spaces, are at most {@value #MAX_LENGTH} characters long and
 * a appointment has at most {@value #MAX_TAGS} of them.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class AppointmentTags {

    public static final int MAX_TAGS = 20;
    public static final int MAX_LENGTH = 30;

    private final AppointmentTagRepository appointmentTagRepository;
    private final JdbcAggregateTemplate aggregateTemplate;

    public AppointmentTags(AppointmentTagRepository appointmentTagRepository, JdbcAggregateTemplate aggregateTemplate) {
        this.appointmentTagRepository = appointmentTagRepository;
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

    public Appointment load(Appointment appointment) {
        return appointment.toBuilder().tags(names(appointmentTagRepository.findByAppointmentId(appointment.id()))).build();
    }

    /** The appointments with their tags, loaded with one query. */
    public List<Appointment> load(List<Appointment> appointments) {
        var byId = appointmentTagRepository.findByAppointmentIdIn(appointments.stream().map(Appointment::id).toList()).stream()
                .collect(Collectors.groupingBy(AppointmentTag::appointmentId));
        return appointments.stream()
                .map(appointment -> appointment.toBuilder().tags(names(byId.getOrDefault(appointment.id(), List.of()))).build())
                .toList();
    }

    /** Replaces the tags of the saved appointment by the normalized given ones and returns the appointment with them. */
    public Appointment replace(Appointment appointment, List<String> tags) {
        var normalized = normalize(tags);
        appointmentTagRepository.deleteByAppointmentId(appointment.id());
        aggregateTemplate.insertAll(normalized.stream().map(tag -> new AppointmentTag(null, appointment.id(), tag)).toList());
        return appointment.toBuilder().tags(normalized.stream().sorted().toList()).build();
    }

    /** The ids of the appointments that have the tag. */
    public Set<UUID> idsOf(String tag) {
        return appointmentTagRepository.findByTag(normalizeOne(tag)).stream()
                .map(AppointmentTag::appointmentId)
                .collect(Collectors.toUnmodifiableSet());
    }

    /** All tags of the given appointments, sorted. */
    public List<String> tagsOf(Collection<UUID> appointmentIds) {
        return appointmentTagRepository.findByAppointmentIdIn(appointmentIds).stream()
                .map(AppointmentTag::tag)
                .distinct()
                .sorted(Comparator.naturalOrder())
                .toList();
    }

    private String normalizeOne(String tag) {
        var normalized = normalize(List.of(tag));
        return normalized.isEmpty() ? "" : normalized.getFirst();
    }

    private List<String> names(List<AppointmentTag> tags) {
        return tags.stream().map(AppointmentTag::tag).sorted().toList();
    }
}
