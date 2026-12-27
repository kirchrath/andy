package de.kirchrath.andy.analysis.outbound;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;

import javax.net.ssl.SSLException;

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
    public boolean isReachable(AiProviderTypeDto type, String baseUrl) {
        try {
            var request = HttpRequest.newBuilder(URI.create(baseUrl == null ? defaultUrl(type) : baseUrl))
                    .timeout(properties.reachTimeout()).build();
            httpClient.send(request, HttpResponse.BodyHandlers.discarding());
            return true;
        } catch (HttpConnectTimeoutException e) {
            return false;
        } catch (IllegalArgumentException | SSLException | HttpTimeoutException e) {
            return true;
        } catch (IOException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return true;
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
