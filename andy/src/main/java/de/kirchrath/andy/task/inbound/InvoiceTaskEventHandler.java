package de.kirchrath.andy.task.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.ElementTaskEventDto;
import de.kirchrath.andy.platform.api.EventHandler;
import de.kirchrath.andy.task.api.TaskSourceDto;
import de.kirchrath.andy.task.services.TaskApplicationService;

/** The tasks to pay invoices. */
@Component
public class InvoiceTaskEventHandler {

    private final TaskApplicationService applicationService;

    public InvoiceTaskEventHandler(TaskApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.invoice-task}",
            retryTopic = "${app.kafka.topics.invoice-task-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.invoice-task}")
    public void handle(ElementTaskEventDto event) {
        applicationService.applyFromElement(event, TaskSourceDto.INVOICE);
    }
}
