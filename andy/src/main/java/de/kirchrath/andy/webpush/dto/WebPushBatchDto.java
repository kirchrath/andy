package de.kirchrath.andy.webpush.dto;

import java.util.List;

/** What the sending needs: the key pair of the tenant (the private key decrypted) and the browsers of a member. */
public record WebPushBatchDto(String publicKey, String privateKey, List<WebPushSubscriptionDto> subscriptions) {

    @Override
    public String toString() {
        return "WebPushBatchDto[subscriptions=" + subscriptions.size() + "]";
    }
}
