package de.kirchrath.andy.analysis.outbound;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

/** Asks a provider something small, but not for longer than the timeout. */
@Component
public class AiTestClient {

    /** @throws IllegalStateException if the provider fails or does not answer in time */
    public String ask(ChatClient client, String prompt, Duration timeout) {
        var answer = CompletableFuture.supplyAsync(() -> client.prompt().user(prompt).call().content());
        try {
            var content = answer.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
            return content == null ? "" : content;
        } catch (TimeoutException exception) {
            answer.cancel(true);
            throw new IllegalStateException("No answer within " + timeout.toSeconds() + " seconds", exception);
        } catch (ExecutionException exception) {
            throw new IllegalStateException(String.valueOf(exception.getCause().getMessage()), exception.getCause());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("The test was interrupted", exception);
        }
    }
}
