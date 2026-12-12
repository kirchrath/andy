package de.kirchrath.andy.analysis.services;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.data.entity.AiProviderType;
import de.kirchrath.andy.analysis.exception.InvalidBaseUrlException;
import de.kirchrath.andy.platform.api.ServerEdition;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantLimits;

/**
 * The server calls the address of a provider itself: only public https addresses, so a tenant cannot reach services of
 * the server (SSRF). Without an address Anthropic and OpenAI use their public API. Ollama needs the permission of the
 * operator (see {@link TenantLimits#ollamaAllowed}) and then an address of the tenant's choice, also a private one (accepted
 * risk of the operator, see TASK-55).
 */
@Component
@ServerEdition
public class ServerBaseUrlPolicy implements BaseUrlPolicy {

    private static final String HTTPS = "https";
    private static final String HTTP = "http";

    /** Resolves the addresses of a host name. */
    interface Resolver {

        InetAddress[] resolve(String host) throws UnknownHostException;
    }

    private final TenantLimits limits;
    private final TenantContext tenantContext;
    private final Resolver resolver;

    @Autowired
    public ServerBaseUrlPolicy(TenantLimits limits, TenantContext tenantContext) {
        this(limits, tenantContext, InetAddress::getAllByName);
    }

    ServerBaseUrlPolicy(TenantLimits limits, TenantContext tenantContext, Resolver resolver) {
        this.limits = limits;
        this.tenantContext = tenantContext;
        this.resolver = resolver;
    }

    @Override
    public boolean ollamaAllowed() {
        return limits.ollamaAllowed(tenantContext.current().orElseThrow());
    }

    @Override
    public void check(AiProviderType type, String baseUrl) {
        if (type == AiProviderType.OLLAMA) {
            checkOllama(baseUrl);
            return;
        }
        if (baseUrl == null) {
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

    private void checkOllama(String baseUrl) {
        if (!ollamaAllowed()) {
            throw new InvalidBaseUrlException("Ollama is not enabled for this tenant");
        }
        if (baseUrl == null) {
            throw new InvalidBaseUrlException("Ollama needs the address of its server");
        }
        var uri = parse(baseUrl);
        var scheme = uri.getScheme();
        var web = HTTPS.equalsIgnoreCase(scheme) || HTTP.equalsIgnoreCase(scheme);
        if (!web || uri.getHost() == null || uri.getUserInfo() != null) {
            throw new InvalidBaseUrlException("Only http or https addresses with a host and without user info may be used");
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
