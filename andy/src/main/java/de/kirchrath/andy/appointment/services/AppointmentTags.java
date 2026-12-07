package de.kirchrath.andy.appointment.services;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.platform.api.TagNames;
import de.kirchrath.andy.appointment.data.entity.Appointment;
import de.kirchrath.andy.appointment.data.entity.AppointmentTag;
import de.kirchrath.andy.appointment.data.repository.AppointmentTagRepository;

/**
 * The tags of appointments. They are stored in an own table; the appointment carries them as a transient list, which this class fills and
 * replaces (see {@link TagNames} for the rules).
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class AppointmentTags {

    private final AppointmentTagRepository appointmentTagRepository;
    private final JdbcAggregateTemplate aggregateTemplate;

    public AppointmentTags(AppointmentTagRepository appointmentTagRepository, JdbcAggregateTemplate aggregateTemplate) {
        this.appointmentTagRepository = appointmentTagRepository;
        this.aggregateTemplate = aggregateTemplate;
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
        var normalized = TagNames.normalize(tags, TagNames.MAX_PER_ELEMENT);
        appointmentTagRepository.deleteByAppointmentId(appointment.id());
        aggregateTemplate.insertAll(normalized.stream().map(tag -> new AppointmentTag(null, appointment.id(), tag)).toList());
        return appointment.toBuilder().tags(normalized.stream().sorted().toList()).build();
    }

    /** The ids of the appointments that have the tag. */
    public Set<UUID> idsOf(String tag) {
        var normalized = TagNames.normalize(List.of(tag), 1);
        return normalized.isEmpty() ? Set.of() : appointmentTagRepository.findByTag(normalized.getFirst()).stream()
                .map(AppointmentTag::appointmentId)
                .collect(Collectors.toUnmodifiableSet());
    }

    /** All tags of all appointments, sorted. */
    public List<String> all() {
        return appointmentTagRepository.findAll().stream()
                .map(AppointmentTag::tag)
                .distinct()
                .sorted(Comparator.naturalOrder())
                .toList();
    }

    private static List<String> names(List<AppointmentTag> tags) {
        return tags.stream().map(AppointmentTag::tag).sorted().toList();
    }
}
