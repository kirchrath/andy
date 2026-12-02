package de.kirchrath.andy.graph;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import de.kirchrath.andy.graph.dto.alert.AlertEventDto;
import de.kirchrath.andy.graph.dto.appointment.AppointmentEventDto;
import de.kirchrath.andy.graph.dto.contract.ContractEventDto;
import de.kirchrath.andy.graph.dto.invoice.InvoiceEventDto;
import de.kirchrath.andy.graph.dto.shopping.ShoppingItemEventDto;
import de.kirchrath.andy.graph.dto.note.NoteEventDto;
import de.kirchrath.andy.graph.dto.project.ProjectEventDto;
import de.kirchrath.andy.graph.dto.task.TaskEventDto;
import tools.jackson.databind.json.JsonMapper;

/** Events of the element services as the Kafka listeners read them, built from JSON. */
public class EventFactory {

    public static final String CREATED = "2026-11-20T10:00:00Z";
    public static final String MODIFIED = "2026-11-25T10:00:00Z";

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final String modified;

    public EventFactory() {
        this(MODIFIED);
    }

    private EventFactory(String modified) {
        this.modified = modified;
    }

    /** The same factory for events that were last changed at the given time. */
    public EventFactory modifiedAt(String modified) {
        return new EventFactory(modified);
    }

    public String taskJson(UUID id, long version, String area, String title, String status, String dueDate,
            UUID projectId, String... tags) {
        return event(id, version, CREATED, modified, """
                "area": "%s", "title": "%s", "status": "%s", "priority": "NORMAL", "source": "CORE", "edited": false%s%s,
                "tags": %s""".formatted(area, title, status, optional("dueDate", dueDate),
                optional("projectId", projectId == null ? null : projectId.toString()), tagsJson(tags)));
    }

    public TaskEventDto task(UUID id, long version, String area, String title, String status, String dueDate,
            UUID projectId, String... tags) {
        return read(taskJson(id, version, area, title, status, dueDate, projectId, tags), TaskEventDto.class);
    }

    public NoteEventDto note(UUID id, long version, String area, String title, String status, String created,
            UUID projectId, String... tags) {
        return read(event(id, version, created, modified, """
                "area": "%s", "title": "%s", "summary": "S", "status": "%s", "source": "CORE", "edited": false%s,
                "tags": %s""".formatted(area, title, status,
                optional("projectId", projectId == null ? null : projectId.toString()), tagsJson(tags))),
                NoteEventDto.class);
    }

    public AppointmentEventDto appointment(UUID id, long version, String area, String title, String status,
            String start, String end, boolean allDay, UUID projectId, String... tags) {
        return read(event(id, version, CREATED, modified, """
                "area": "%s", "title": "%s", "status": "%s", "start": "%s", "allDay": %s, "source": "CORE",
                "edited": false%s%s, "tags": %s""".formatted(area, title, status, start, allDay,
                optional("end", end), optional("projectId", projectId == null ? null : projectId.toString()),
                tagsJson(tags))), AppointmentEventDto.class);
    }

    public AlertEventDto alert(UUID id, long version, String area, String title, String status, String created,
            UUID projectId, String... tags) {
        return read(event(id, version, created, modified, """
                "area": "%s", "title": "%s", "message": "M", "severity": "INFO", "status": "%s", "source": "CORE"%s,
                "tags": %s""".formatted(area, title, status,
                optional("projectId", projectId == null ? null : projectId.toString()), tagsJson(tags))),
                AlertEventDto.class);
    }

    public InvoiceEventDto invoice(UUID id, long version, String area, String issuer, String status, String dueDate,
            UUID projectId, String... tags) {
        return read(event(id, version, CREATED, modified, """
                "area": "%s", "issuer": "%s", "amount": 12.5, "currency": "EUR", "status": "%s", "source": "CORE",
                "edited": false%s%s, "tags": %s""".formatted(area, issuer, status, optional("dueDate", dueDate),
                optional("projectId", projectId == null ? null : projectId.toString()), tagsJson(tags))),
                InvoiceEventDto.class);
    }

    public ContractEventDto contract(UUID id, long version, String area, String title, String status,
            String cancellationDeadline, UUID projectId, String... tags) {
        return read(event(id, version, CREATED, modified, """
                "area": "%s", "counterparty": "Partner", "title": "%s", "status": "%s", "source": "CORE",
                "edited": false%s%s, "tags": %s""".formatted(area, title, status,
                optional("cancellationDeadline", cancellationDeadline),
                optional("projectId", projectId == null ? null : projectId.toString()), tagsJson(tags))),
                ContractEventDto.class);
    }

    public ShoppingItemEventDto shoppingItem(UUID id, long version, String area, String name, String status,
            UUID projectId) {
        return read(event(id, version, CREATED, modified, """
                "area": "%s", "name": "%s", "status": "%s", "source": "CORE", "edited": false%s"""
                .formatted(area, name, status, optional("projectId", projectId == null ? null : projectId.toString()))),
                ShoppingItemEventDto.class);
    }

    public ProjectEventDto project(UUID id, long version, String area, String name, String status) {
        return read(event(id, version, CREATED, modified,
                "\"area\": \"%s\", \"name\": \"%s\", \"status\": \"%s\"".formatted(area, name, status)),
                ProjectEventDto.class);
    }

    private String event(UUID id, long version, String created, String modified, String data) {
        return """
                {"id": "%s",
                 "audit": {"createdDate": "%s", "lastModifiedDate": "%s", "version": %d},
                 "data": {%s}}""".formatted(id, created, modified, version, data);
    }

    private String optional(String name, String value) {
        return value == null ? "" : ", \"%s\": \"%s\"".formatted(name, value);
    }

    private String tagsJson(String... tags) {
        return List.of(tags).stream().map(tag -> "\"" + tag + "\"").collect(Collectors.joining(", ", "[", "]"));
    }

    private <T> T read(String json, Class<T> type) {
        return jsonMapper.readValue(json, type);
    }
}
