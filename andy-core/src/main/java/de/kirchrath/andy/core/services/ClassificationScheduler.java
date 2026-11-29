package de.kirchrath.andy.core.services;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ClassificationScheduler {

    private final ClassificationApplicationService classificationApplicationService;

    public ClassificationScheduler(ClassificationApplicationService classificationApplicationService) {
        this.classificationApplicationService = classificationApplicationService;
    }

    @Scheduled(fixedDelayString = "${app.classification.interval}")
    public void classifyReceivedEvents() {
        classificationApplicationService.findInboundEventIdsToClassify()
                .forEach(classificationApplicationService::classify);
    }
}
