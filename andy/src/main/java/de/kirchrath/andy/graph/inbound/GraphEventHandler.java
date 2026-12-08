package de.kirchrath.andy.graph.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.appointment.api.AppointmentEventDto;
import de.kirchrath.andy.contract.api.ContractEventDto;
import de.kirchrath.andy.graph.services.GraphApplicationService;
import de.kirchrath.andy.invoice.api.InvoiceEventDto;
import de.kirchrath.andy.note.api.NoteEventDto;
import de.kirchrath.andy.platform.api.EventHandler;
import de.kirchrath.andy.project.api.ProjectEventDto;
import de.kirchrath.andy.task.api.TaskEventDto;

/** The events of the elements and projects of the tenant, which keep the graph up to date. */
@Component
public class GraphEventHandler {

    private final GraphApplicationService applicationService;

    public GraphEventHandler(GraphApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.task}",
            retryTopic = "${app.kafka.topics.graph-task-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.task}")
    public void handle(TaskEventDto event) {
        applicationService.process(event);
    }

    @EventHandler(
            topics = "${app.kafka.topics.note}",
            retryTopic = "${app.kafka.topics.graph-note-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.note}")
    public void handle(NoteEventDto event) {
        applicationService.process(event);
    }

    @EventHandler(
            topics = "${app.kafka.topics.appointment}",
            retryTopic = "${app.kafka.topics.graph-appointment-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.appointment}")
    public void handle(AppointmentEventDto event) {
        applicationService.process(event);
    }

    @EventHandler(
            topics = "${app.kafka.topics.contract-contract}",
            retryTopic = "${app.kafka.topics.graph-contract-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.contract-contract}")
    public void handle(ContractEventDto event) {
        applicationService.process(event);
    }

    @EventHandler(
            topics = "${app.kafka.topics.invoice-invoice}",
            retryTopic = "${app.kafka.topics.graph-invoice-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.invoice-invoice}")
    public void handle(InvoiceEventDto event) {
        applicationService.process(event);
    }

    @EventHandler(
            topics = "${app.kafka.topics.project}",
            retryTopic = "${app.kafka.topics.graph-project-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.project}")
    public void handle(ProjectEventDto event) {
        applicationService.process(event);
    }
}
