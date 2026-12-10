package de.kirchrath.andy.analysis.outbound;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.api.AnalysisAppointmentEventDto;
import de.kirchrath.andy.analysis.api.AnalysisContractEventDto;
import de.kirchrath.andy.analysis.api.AnalysisInvoiceEventDto;
import de.kirchrath.andy.analysis.api.AnalysisNoteEventDto;
import de.kirchrath.andy.analysis.api.AnalysisShoppingEventDto;
import de.kirchrath.andy.analysis.api.AnalysisTaskEventDto;
import de.kirchrath.andy.analysis.config.AnalysisTopicProperties;
import de.kirchrath.andy.analysis.dto.ElementTypeDto;
import de.kirchrath.andy.analysis.dto.ExtractedAppointmentDto;
import de.kirchrath.andy.analysis.dto.InputElementDto;
import de.kirchrath.andy.analysis.dto.ExtractedNoteDto;
import de.kirchrath.andy.analysis.dto.ExtractedContractDto;
import de.kirchrath.andy.analysis.dto.ExtractedInvoiceDto;
import de.kirchrath.andy.analysis.dto.ExtractedShoppingDto;
import de.kirchrath.andy.analysis.dto.ExtractedTaskDto;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.TagNames;
import de.kirchrath.andy.analysis.api.AnalysisProjectEventDto;
import de.kirchrath.andy.analysis.dto.ProjectSuggestionDto;

/**
 * Publishes the elements found in an input. The id of an element derives from the input, its type and its position, so an
 * analysis repeated after a failure creates no duplicates.
 */
@Component
public class AnalysisElementPublisher {

    /** How many tags the AI may give an element. */
    private static final int MAX_TAGS = 10;
    private static final int MAX_DURATION_MONTHS = 600;
    private static final int MAX_NOTICE_AMOUNT = 999;
    private static final java.math.BigDecimal MAX_COST = new java.math.BigDecimal("999999999999.99");
    private static final java.util.regex.Pattern CURRENCY = java.util.regex.Pattern.compile("[A-Z]{3}");

    private final EventPublisher eventPublisher;
    private final AnalysisTopicProperties topics;

    public AnalysisElementPublisher(EventPublisher eventPublisher, AnalysisTopicProperties topics) {
        this.eventPublisher = eventPublisher;
        this.topics = topics;
    }

    public InputElementDto publishTask(UUID inputId, UUID projectId, de.kirchrath.andy.platform.api.ElementOriginDto origin,
            String triggeredBy, int position, ExtractedTaskDto task) {
        var id = idOf(inputId, "task", position);
        eventPublisher.publish(topics.analysisTask(), id, new AnalysisTaskEventDto(id, inputId, triggeredBy, task.title().strip(),
                task.description(), task.dueDate(), task.priority(), TagNames.normalize(task.tags(), MAX_TAGS), projectId, origin));
        return new InputElementDto(ElementTypeDto.TASK, id, task.title().strip());
    }

    public InputElementDto publishAppointment(UUID inputId, UUID projectId, de.kirchrath.andy.platform.api.ElementOriginDto origin,
            String triggeredBy, int position, ExtractedAppointmentDto appointment) {
        var id = idOf(inputId, "appointment", position);
        eventPublisher.publish(topics.analysisAppointment(), id, new AnalysisAppointmentEventDto(id, inputId, triggeredBy,
                appointment.title().strip(), appointment.start(), appointment.end(), appointment.allDay(),
                appointment.location(), appointment.description(), TagNames.normalize(appointment.tags(), MAX_TAGS), projectId, origin));
        return new InputElementDto(ElementTypeDto.APPOINTMENT, id, appointment.title().strip());
    }

    public InputElementDto publishNote(UUID inputId, UUID projectId, de.kirchrath.andy.platform.api.ElementOriginDto origin,
            String triggeredBy, int position, ExtractedNoteDto note) {
        var id = idOf(inputId, "note", position);
        eventPublisher.publish(topics.analysisNote(), id,
                new AnalysisNoteEventDto(id, inputId, triggeredBy, note.title().strip(), note.summary().strip(),
                        TagNames.normalize(note.tags(), MAX_TAGS), projectId, origin));
        return new InputElementDto(ElementTypeDto.NOTE, id, note.title().strip());
    }

    public InputElementDto publishShopping(UUID inputId, String triggeredBy, int position, ExtractedShoppingDto item) {
        var id = idOf(inputId, "shopping", position);
        eventPublisher.publish(topics.analysisShopping(), id, new AnalysisShoppingEventDto(id, inputId, triggeredBy,
                item.text().strip(), item.quantity() == null || item.quantity() < 1 ? 1 : item.quantity(), item.action()));
        return new InputElementDto(ElementTypeDto.SHOPPING, id, item.text().strip());
    }

    /** Publishes the contract; the values of the AI that cannot be right (a negative duration, a currency that is no code) are left out. */
    public InputElementDto publishContract(UUID inputId, String triggeredBy, int position, ExtractedContractDto contract) {
        var id = idOf(inputId, "contract", position);
        var noticeComplete = isBetween(contract.noticeAmount(), 0, MAX_NOTICE_AMOUNT) && contract.noticeUnit() != null;
        var cost = plausibleAmount(contract.costAmount());
        eventPublisher.publish(topics.analysisContract(), id, new AnalysisContractEventDto(id, inputId, triggeredBy,
                blankToNull(contract.provider()), contract.title().strip(), blankToNull(contract.contractNumber()),
                contract.startDate(), isBetween(contract.durationMonths(), 1, MAX_DURATION_MONTHS) ? contract.durationMonths() : null,
                noticeComplete ? contract.noticeAmount() : null, noticeComplete ? contract.noticeUnit() : null, cost,
                cost == null ? null : plausibleCurrency(contract.costCurrency()),
                cost == null ? null : contract.costInterval()));
        return new InputElementDto(ElementTypeDto.CONTRACT, id, contract.title().strip());
    }

    /** Publishes the invoice; an amount or a currency that cannot be right is left out together with its partner. */
    public InputElementDto publishInvoice(UUID inputId, String triggeredBy, int position, ExtractedInvoiceDto invoice) {
        var id = idOf(inputId, "invoice", position);
        var amount = plausibleAmount(invoice.amount());
        eventPublisher.publish(topics.analysisInvoice(), id, new AnalysisInvoiceEventDto(id, inputId, triggeredBy,
                invoice.sender().strip(), blankToNull(invoice.invoiceNumber()), amount,
                amount == null ? null : plausibleCurrency(invoice.currency()), invoice.invoiceDate(), invoice.dueDate()));
        return new InputElementDto(ElementTypeDto.INVOICE, id, invoice.sender().strip());
    }

    private static java.math.BigDecimal plausibleAmount(java.math.BigDecimal amount) {
        return amount != null && amount.signum() >= 0 && amount.compareTo(MAX_COST) <= 0 ? amount : null;
    }

    private static String plausibleCurrency(String currency) {
        return currency != null && CURRENCY.matcher(currency).matches() ? currency : null;
    }

    private static boolean isBetween(Integer value, int min, int max) {
        return value != null && value >= min && value <= max;
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }

    /** Proposes a new project for the input; the elements of the input carry the returned id. */
    public UUID publishProject(UUID inputId, ProjectSuggestionDto project) {
        var id = idOf(inputId, "project", 0);
        eventPublisher.publish(topics.analysisProject(), id, new AnalysisProjectEventDto(id, inputId,
                project.name().strip(), project.description() == null || project.description().isBlank()
                        ? null : project.description().strip()));
        return id;
    }

    private static UUID idOf(UUID inputId, String type, int position) {
        return UUID.nameUUIDFromBytes((inputId + ":" + type + ":" + position).getBytes(StandardCharsets.UTF_8));
    }
}
