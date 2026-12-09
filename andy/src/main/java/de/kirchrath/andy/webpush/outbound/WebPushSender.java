package de.kirchrath.andy.webpush.outbound;

import java.security.Security;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.ServerEdition;
import de.kirchrath.andy.platform.api.HostNotAllowedException;
import de.kirchrath.andy.platform.api.HostPolicy;
import de.kirchrath.andy.webpush.config.WebPushProperties;
import de.kirchrath.andy.webpush.dto.WebPushSubscriptionDto;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.PushService;

/** Sends one message to the push service of a browser. */
@Component
@ServerEdition
public class WebPushSender {

    /** SENT: accepted; GONE: the browser unsubscribed (the subscription is useless now); FAILED: try again with the next notification. */
    public enum Result { SENT, GONE, FAILED }

    private static final int NOT_FOUND = 404;
    private static final int GONE = 410;
    private static final int STATUS_CLASS = 100;
    private static final int SUCCESS_CLASS = 2;

    private final WebPushProperties properties;
    private final HostPolicy hostPolicy;

    public WebPushSender(WebPushProperties properties, HostPolicy hostPolicy) {
        this.properties = properties;
        this.hostPolicy = hostPolicy;
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
    }

    public Result send(String publicKey, String privateKey, WebPushSubscriptionDto subscription, String payload) {
        try {
            hostPolicy.check(java.net.URI.create(subscription.endpoint()).getHost());
            var service = new PushService(publicKey, privateKey, properties.subject());
            var notification = new Notification(subscription.endpoint(), subscription.p256dh(), subscription.auth(), payload.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                    (int) properties.ttl().toSeconds());
            var status = service.send(notification, nl.martijndwars.webpush.Encoding.AES128GCM).getStatusLine().getStatusCode();
            if (status / STATUS_CLASS == SUCCESS_CLASS) {
                return Result.SENT;
            }
            return status == NOT_FOUND || status == GONE ? Result.GONE : Result.FAILED;
        } catch (HostNotAllowedException e) {
            return Result.GONE;
        } catch (Exception e) {
            return Result.FAILED;
        }
    }
}
