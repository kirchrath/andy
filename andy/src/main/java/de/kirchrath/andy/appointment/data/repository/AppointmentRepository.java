package de.kirchrath.andy.appointment.data.repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.PagingAndSortingRepository;

import de.kirchrath.andy.appointment.data.entity.Appointment;

public interface AppointmentRepository
        extends ListCrudRepository<Appointment, UUID>, PagingAndSortingRepository<Appointment, UUID> {

    Page<Appointment> findByEffectiveEndGreaterThanEqual(OffsetDateTime now, Pageable pageable);

    Page<Appointment> findByEffectiveEndLessThan(OffsetDateTime now, Pageable pageable);

    /** All appointments that overlap the range from (inclusive) to (exclusive). */
    List<Appointment> findByStartLessThanAndEffectiveEndGreaterThan(OffsetDateTime to, OffsetDateTime from, Sort sort);

    List<Appointment> findByProjectIdAndEditedFalse(UUID projectId);

    boolean existsByTitleIgnoreCaseAndStart(String title, OffsetDateTime start);
}
