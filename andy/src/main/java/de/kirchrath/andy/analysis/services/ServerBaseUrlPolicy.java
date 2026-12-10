package de.kirchrath.andy.analysis.services;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.data.entity.AiProviderType;
import de.kirchrath.andy.analysis.exception.InvalidBaseUrlException;
import de.kirchrath.andy.platform.api.ServerEdition;

/**
 * The server calls the address of a provider itself: only public https addresses, so a tenant cannot reach services of
 * the server (SSRF). Without an address Anthropic and OpenAI use their public API; Ollama would use localhost.
 */
@Component
@ServerEdition
public class ServerBaseUrlPolicy implements BaseUrlPolicy {

    private static final String HTTPS = "https";

    /** Resolves the addresses of a host name. */
    interface Resolver {

        InetAddress[] resolve(String host) throws UnknownHostException;
    }

    private final Resolver resolver;

    public ServerBaseUrlPolicy() {
        this(InetAddress::getAllByName);
    }

    ServerBaseUrlPolicy(Resolver resolver) {
        this.resolver = resolver;
    }

    @Override
    public void check(AiProviderType type, String baseUrl) {
        if (baseUrl == null) {
            if (type == AiProviderType.OLLAMA) {
                throw new InvalidBaseUrlException("Ollama needs a public https address on the server");
            }
            return;
        }
        var uri = parse(baseUrl);
        if (!HTTPS.equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) {
            throw new InvalidBaseUrlException("Only https addresses with a host and without user info may be used");
        }
        for (var address : resolve(uri.getHost())) {
            if (!isPublic(address)) {
                throw new InvalidBaseUrlException("The address " + uri.getHost() + " is not public");
            }
        }
    }

    private static URI parse(String baseUrl) {
        try {
            return new URI(baseUrl);
        } catch (URISyntaxException e) {
            throw new InvalidBaseUrlException("The address is no URL");
        }
    }

    private InetAddress[] resolve(String host) {
        try {
            return resolver.resolve(host);
        } catch (UnknownHostException e) {
            throw new InvalidBaseUrlException("The host " + host + " is unknown");
        }
    }

    private static boolean isPublic(InetAddress address) {
        return !(address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()
                || isUniqueLocal(address));
    }

    /** IPv6 unique local addresses (fc00::/7) are private, but Java does not count them as site local. */
    private static boolean isUniqueLocal(InetAddress address) {
        return address instanceof Inet6Address && (address.getAddress()[0] & 0xfe) == 0xfc;
    }
}
