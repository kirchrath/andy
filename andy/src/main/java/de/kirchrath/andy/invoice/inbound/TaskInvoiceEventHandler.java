package de.kirchrath.andy.invoice.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.invoice.services.InvoiceApplicationService;
import de.kirchrath.andy.platform.api.EventHandler;
import de.kirchrath.andy.task.api.TaskEventDto;
import de.kirchrath.andy.task.api.TaskSourceDto;

/** A task to pay an invoice that was completed or reopened pays or reopens the invoice. */
@Component
public class TaskInvoiceEventHandler {

    private final InvoiceApplicationService applicationService;

    public TaskInvoiceEventHandler(InvoiceApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.task}",
            retryTopic = "${app.kafka.topics.invoice-task-changes-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.task}")
    public void handle(TaskEventDto event) {
        if (event.data().source() == TaskSourceDto.INVOICE) {
            applicationService.applyTaskStatus(event.data().sourceId(), event.data().status());
        }
    }
}
