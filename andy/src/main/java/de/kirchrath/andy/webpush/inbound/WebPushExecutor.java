package de.kirchrath.andy.webpush.inbound;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.ServerEdition;

/** Where the messages are sent from: a thread for each, so a slow push service holds nobody up. */
@Component
@ServerEdition
public class WebPushExecutor {

    private final Executor executor = Executors.newVirtualThreadPerTaskExecutor();

    public Executor executor() {
        return executor;
    }
}
