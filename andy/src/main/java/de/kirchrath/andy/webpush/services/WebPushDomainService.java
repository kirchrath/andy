package de.kirchrath.andy.webpush.services;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.platform.api.ServerEdition;
import de.kirchrath.andy.platform.api.CurrentUser;
import de.kirchrath.andy.platform.api.HostNotAllowedException;
import de.kirchrath.andy.platform.api.HostPolicy;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.webpush.data.entity.WebPushKey;
import de.kirchrath.andy.webpush.data.entity.WebPushSubscription;
import de.kirchrath.andy.webpush.data.repository.WebPushKeyRepository;
import de.kirchrath.andy.webpush.data.repository.WebPushSubscriptionRepository;
import de.kirchrath.andy.webpush.dto.WebPushBatchDto;
import de.kirchrath.andy.webpush.dto.WebPushKeyDto;
import de.kirchrath.andy.webpush.dto.WebPushSubscriptionDto;
import de.kirchrath.andy.webpush.exception.InvalidWebPushSubscriptionException;
import de.kirchrath.andy.webpush.outbound.VapidKeyGenerator;

/** The key pair of the tenant and the browsers of its members that take pushed notifications. */
@Service
@ServerEdition
@Transactional
public class WebPushDomainService {

    private final WebPushKeyRepository keys;
    private final WebPushSubscriptionRepository subscriptions;
    private final VapidKeyGenerator generator;
    private final TenantEncryption encryption;
    private final HostPolicy hostPolicy;
    private final CurrentUser currentUser;

    public WebPushDomainService(WebPushKeyRepository keys, WebPushSubscriptionRepository subscriptions, VapidKeyGenerator generator,
            TenantEncryption encryption, HostPolicy hostPolicy, CurrentUser currentUser) {
        this.keys = keys;
        this.subscriptions = subscriptions;
        this.generator = generator;
        this.encryption = encryption;
        this.hostPolicy = hostPolicy;
        this.currentUser = currentUser;
    }

    /** The public key; the pair is made when it is first asked for. */
    public WebPushKeyDto publicKey() {
        return new WebPushKeyDto(key().publicKey());
    }

    /** A browser that subscribes again (same address) takes the place of the old subscription, also if another member had it. */
    public void subscribe(WebPushSubscriptionDto subscription) {
        check(subscription.endpoint());
        var existing = subscriptions.findByEndpoint(subscription.endpoint());
        var saved = existing.map(found -> found.toBuilder().owner(owner()).p256dh(subscription.p256dh()).auth(subscription.auth()).build())
                .orElseGet(() -> WebPushSubscription.builder().owner(owner()).endpoint(subscription.endpoint())
                        .p256dh(subscription.p256dh()).auth(subscription.auth()).build());
        subscriptions.save(saved);
    }

    public void unsubscribe(String endpoint) {
        subscriptions.findByEndpoint(endpoint).filter(found -> found.owner().equals(owner())).ifPresent(subscriptions::delete);
    }

    /** @return the key pair and the browsers of the recipient; {@code null} if there is no browser */
    @Transactional(readOnly = true)
    public WebPushBatchDto batch(String recipient) {
        var browsers = subscriptions.findByOwner(recipient);
        if (browsers.isEmpty()) {
            return null;
        }
        var key = key();
        return new WebPushBatchDto(key.publicKey(), encryption.decrypt(key.privateKey()),
                browsers.stream().map(found -> new WebPushSubscriptionDto(found.endpoint(), found.p256dh(), found.auth())).toList());
    }

    public void remove(List<String> endpoints) {
        endpoints.forEach(subscriptions::deleteByEndpoint);
    }

    private WebPushKey key() {
        return keys.findKey().orElseGet(() -> {
            var pair = generator.generate();
            return keys.save(WebPushKey.builder().publicKey(pair.publicKey()).privateKey(encryption.encrypt(pair.privateKey())).build());
        });
    }

    private void check(String endpoint) {
        URI uri;
        try {
            uri = URI.create(endpoint);
        } catch (IllegalArgumentException e) {
            throw new InvalidWebPushSubscriptionException("The address is not valid");
        }
        if (uri.getHost() == null || uri.getUserInfo() != null || !hostPolicy.allowsScheme(uri.getScheme())) {
            throw new InvalidWebPushSubscriptionException("The address may not be used");
        }
        try {
            hostPolicy.check(uri.getHost());
        } catch (HostNotAllowedException e) {
            throw new InvalidWebPushSubscriptionException(e.getMessage());
        }
    }

    private String owner() {
        return currentUser.id().orElseThrow(() -> new IllegalStateException("A subscription needs a signed-in user"));
    }
}
