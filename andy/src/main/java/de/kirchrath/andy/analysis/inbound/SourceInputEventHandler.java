package de.kirchrath.andy.analysis.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.services.InputApplicationService;
import de.kirchrath.andy.platform.api.EventHandler;
import de.kirchrath.andy.source.api.SourceInputEventDto;

/** The entries the sources of the tenant read: each becomes an input that is analyzed like a manual one. */
@Component
public class SourceInputEventHandler {

    private final InputApplicationService applicationService;

    public SourceInputEventHandler(InputApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.source-input}",
            retryTopic = "${app.kafka.topics.source-input-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.source-input}")
    public void handle(SourceInputEventDto event) {
        applicationService.createFromSource(event);
    }
}
