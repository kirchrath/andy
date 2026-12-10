package de.kirchrath.andy.webpush.services;

import java.util.List;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.platform.api.ServerEdition;
import de.kirchrath.andy.webpush.dto.WebPushBatchDto;
import de.kirchrath.andy.webpush.dto.WebPushKeyDto;
import de.kirchrath.andy.webpush.dto.WebPushSubscriptionDto;

@Service
@ServerEdition
public class WebPushApplicationService {

    private final WebPushDomainService domainService;

    public WebPushApplicationService(WebPushDomainService domainService) {
        this.domainService = domainService;
    }

    public WebPushKeyDto publicKey() {
        return domainService.publicKey();
    }

    public void subscribe(WebPushSubscriptionDto subscription) {
        domainService.subscribe(subscription);
    }

    public void unsubscribe(String endpoint) {
        domainService.unsubscribe(endpoint);
    }

    public WebPushBatchDto batch(String recipient) {
        return domainService.batch(recipient);
    }

    public void remove(List<String> endpoints) {
        domainService.remove(endpoints);
    }
}
