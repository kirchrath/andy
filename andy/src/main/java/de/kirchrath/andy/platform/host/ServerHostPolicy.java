package de.kirchrath.andy.platform.host;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.HostPolicy;
import de.kirchrath.andy.platform.api.ServerEdition;
import de.kirchrath.andy.platform.api.HostNotAllowedException;

/** The server connects to the host itself: only public addresses, so a member cannot reach services of the server (SSRF). */
@Component
@ServerEdition
public class ServerHostPolicy implements HostPolicy {

    /** Resolves the addresses of a host name. */
    interface Resolver {

        InetAddress[] resolve(String host) throws UnknownHostException;
    }

    private final Resolver resolver;

    public ServerHostPolicy() {
        this(InetAddress::getAllByName);
    }

    ServerHostPolicy(Resolver resolver) {
        this.resolver = resolver;
    }

    @Override
    public void check(String host) {
        InetAddress[] addresses;
        try {
            addresses = resolver.resolve(host);
        } catch (UnknownHostException e) {
            throw new HostNotAllowedException("The host " + host + " is unknown");
        }
        for (var address : addresses) {
            if (!isPublic(address)) {
                throw new HostNotAllowedException("The host " + host + " is not public");
            }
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
