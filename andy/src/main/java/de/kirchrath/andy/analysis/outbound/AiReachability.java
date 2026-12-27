package de.kirchrath.andy.analysis.outbound;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.channels.UnresolvedAddressException;

import javax.net.ssl.SSLException;

import org.springframework.core.NestedExceptionUtils;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.config.AnalysisProperties;
import de.kirchrath.andy.analysis.dto.AiProviderTypeDto;

/**
 * Tells whether an AI provider can be reached at all, e.g. because the computer it runs on is asleep. Any answer counts, also an
 * error; so do a wrong address and a broken certificate, which waiting does not repair: the analysis then fails with the reason.
 */
@Component
public class AiReachability {

    private final AnalysisProperties properties;
    private final HttpClient httpClient;

    public AiReachability(AnalysisProperties properties) {
        this.properties = properties;
        this.httpClient = HttpClient.newBuilder().connectTimeout(properties.reachTimeout()).build();
    }

    /** @param baseUrl the address of the API; the default address of the type if {@code null} */
    public Reachability check(AiProviderTypeDto type, String baseUrl) {
        try {
            var request = HttpRequest.newBuilder(URI.create(baseUrl == null ? defaultUrl(type) : baseUrl))
                    .timeout(properties.reachTimeout()).build();
            httpClient.send(request, HttpResponse.BodyHandlers.discarding());
            return Reachability.REACHABLE;
        } catch (HttpConnectTimeoutException e) {
            return Reachability.NOT_REACHABLE;
        } catch (IllegalArgumentException | SSLException | HttpTimeoutException e) {
            return Reachability.REACHABLE;
        } catch (IOException e) {
            return NestedExceptionUtils.getMostSpecificCause(e) instanceof UnresolvedAddressException
                    ? Reachability.ADDRESS_UNKNOWN : Reachability.NOT_REACHABLE;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Reachability.REACHABLE;
        }
    }

    static String defaultUrl(AiProviderTypeDto type) {
        return switch (type) {
            case OLLAMA -> "http://localhost:11434";
            case ANTHROPIC -> "https://api.anthropic.com";
            case OPENAI -> "https://api.openai.com";
        };
    }
}
