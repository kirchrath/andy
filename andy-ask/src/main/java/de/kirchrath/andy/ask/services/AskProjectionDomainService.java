package de.kirchrath.andy.ask.services;

import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.ask.converter.ElementSnapshot;
import de.kirchrath.andy.ask.converter.ElementSnapshotConverter;
import de.kirchrath.andy.ask.data.repository.AskElementRepository;
import de.kirchrath.andy.ask.dto.alert.AlertEventDto;
import de.kirchrath.andy.ask.dto.shopping.ShoppingItemEventDto;
import de.kirchrath.andy.ask.dto.appointment.AppointmentEventDto;
import de.kirchrath.andy.ask.dto.note.NoteEventDto;
import de.kirchrath.andy.ask.dto.project.ProjectEventDto;
import de.kirchrath.andy.ask.dto.task.TaskEventDto;
import lombok.extern.slf4j.Slf4j;

/**
 * Keeps the read model up to date: every event of an element or project sets its row; only newer versions change
 * anything. A rejected project is removed.
 */
@Slf4j
@Service
@Transactional
public class AskProjectionDomainService {

    private final AskElementRepository askElementRepository;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final ElementSnapshotConverter converter;

    public AskProjectionDomainService(
            AskElementRepository askElementRepository,
            JdbcAggregateTemplate aggregateTemplate,
            ElementSnapshotConverter converter) {
        this.askElementRepository = askElementRepository;
        this.aggregateTemplate = aggregateTemplate;
        this.converter = converter;
    }

    public void process(TaskEventDto event) {
        apply(converter.fromTask(event));
    }

    public void process(NoteEventDto event) {
        apply(converter.fromNote(event));
    }

    public void process(AppointmentEventDto event) {
        apply(converter.fromAppointment(event));
    }

    public void process(AlertEventDto event) {
        apply(converter.fromAlert(event));
    }

    public void process(ShoppingItemEventDto event) {
        apply(converter.fromShoppingItem(event));
    }

    public void process(ProjectEventDto event) {
        apply(converter.fromProject(event));
    }

    private void apply(ElementSnapshot snapshot) {
        var existing = askElementRepository.findById(snapshot.id());
        if (existing.isPresent() && existing.get().elementVersion() >= snapshot.version()) {
            log.debug("Ignored {} {} in version {}; version {} was processed already",
                    snapshot.kind(), snapshot.id(), snapshot.version(), existing.get().elementVersion());
            return;
        }
        if (snapshot.rejected()) {
            existing.ifPresent(element -> askElementRepository.deleteById(element.id()));
        } else if (existing.isPresent()) {
            aggregateTemplate.update(snapshot.element());
        } else {
            aggregateTemplate.insert(snapshot.element());
        }
    }
}
