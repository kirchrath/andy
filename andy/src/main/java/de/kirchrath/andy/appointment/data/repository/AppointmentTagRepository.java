package de.kirchrath.andy.appointment.data.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;

import de.kirchrath.andy.appointment.data.entity.AppointmentTag;

public interface AppointmentTagRepository extends ListCrudRepository<AppointmentTag, UUID> {

    List<AppointmentTag> findByAppointmentId(UUID appointmentId);

    List<AppointmentTag> findByAppointmentIdIn(Collection<UUID> appointmentIds);

    List<AppointmentTag> findByTag(String tag);

    void deleteByAppointmentId(UUID appointmentId);
}
