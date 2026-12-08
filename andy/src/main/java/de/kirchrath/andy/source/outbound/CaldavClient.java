package de.kirchrath.andy.source.outbound;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.springframework.stereotype.Component;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;

import de.kirchrath.andy.source.config.SourceProperties;
import de.kirchrath.andy.source.exception.SourceFetchException;

/**
 * Reads a calendar over CalDAV with the HTTP client of the JDK: the changes since a sync token (RFC 6578, {@code
 * sync-collection}) and the entries themselves ({@code calendar-multiget}). Redirects are not followed, so a public server
 * cannot send the service to an address inside the network; answers are limited in size and parsed without DTD.
 */
@Component
public class CaldavClient {

    private static final String DAV = "DAV:";
    private static final String CALDAV = "urn:ietf:params:xml:ns:caldav";
    private static final int MAX_BODY_BYTES = 10 * 1024 * 1024;
    private static final int MULTIGET_CHUNK = 50;
    private static final int MULTI_STATUS = 207;
    private static final int OK = 200;
    private static final int TOO_MANY_REQUESTS = 429;

    private final SourceProperties properties;
    private final HttpClient httpClient;
    private final DocumentBuilderFactory documentBuilderFactory;

    public CaldavClient(SourceProperties properties) {
        this.properties = properties;
        this.httpClient = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(properties.timeout()).build();
        this.documentBuilderFactory = secureFactory();
    }

    /** Asks for the calendar, to show the member whether the source works; reads nothing. */
    public void check(CaldavAccount account) {
        var response = send(account, "PROPFIND", account.url(), "0",
                "<d:propfind xmlns:d=\"DAV:\"><d:prop><d:resourcetype/></d:prop></d:propfind>");
        if (response.status() != MULTI_STATUS && response.status() != OK) {
            throw failure(account, response);
        }
    }

    /** The changes since {@code syncToken}; everything without one or if the server does not know the token any more. */
    public CaldavChanges sync(CaldavAccount account, String syncToken) {
        var full = syncToken == null;
        var response = report(account, account.url(), "0", syncBody(syncToken));
        if (!full && invalidToken(response)) {
            full = true;
            response = report(account, account.url(), "0", syncBody(null));
        }
        if (response.status() != MULTI_STATUS) {
            throw failure(account, response);
        }
        var root = parse(account, response.body());
        var newToken = text(first(root, "sync-token"));
        if (newToken == null) {
            throw new SourceFetchException("The server of " + account.name() + " does not support sync-collection", false);
        }
        var hrefs = new ArrayList<String>();
        var removed = new ArrayList<String>();
        for (var entry : children(root, "response")) {
            var href = text(first(entry, "href"));
            if (href == null || isCollection(account, href)) {
                continue;
            }
            (isNotFound(entry) ? removed : hrefs).add(href);
        }
        return new CaldavChanges(newToken, full, fetch(account, hrefs), List.copyOf(removed));
    }

    private List<CalendarResource> fetch(CaldavAccount account, List<String> hrefs) {
        var resources = new ArrayList<CalendarResource>();
        for (var from = 0; from < hrefs.size(); from += MULTIGET_CHUNK) {
            var chunk = hrefs.subList(from, Math.min(hrefs.size(), from + MULTIGET_CHUNK));
            var body = new StringBuilder("<c:calendar-multiget xmlns:d=\"DAV:\" xmlns:c=\"" + CALDAV + "\">"
                    + "<d:prop><d:getetag/><c:calendar-data/></d:prop>");
            chunk.forEach(href -> body.append("<d:href>").append(escape(href)).append("</d:href>"));
            body.append("</c:calendar-multiget>");
            var response = report(account, account.url(), "1", body.toString());
            if (response.status() != MULTI_STATUS) {
                throw failure(account, response);
            }
            for (var entry : children(parse(account, response.body()), "response")) {
                var data = text(first(entry, "calendar-data"));
                var href = text(first(entry, "href"));
                if (data != null && href != null && !isNotFound(entry)) {
                    resources.add(new CalendarResource(href, data));
                }
            }
        }
        return List.copyOf(resources);
    }

    private static String syncBody(String syncToken) {
        return "<d:sync-collection xmlns:d=\"DAV:\"><d:sync-token>" + (syncToken == null ? "" : escape(syncToken))
                + "</d:sync-token><d:sync-level>1</d:sync-level><d:prop><d:getetag/></d:prop></d:sync-collection>";
    }

    /** RFC 6578: a token the server does not know is answered with the precondition {@code valid-sync-token}. */
    private static boolean invalidToken(Answer response) {
        return response.body().contains("valid-sync-token");
    }

    private Answer report(CaldavAccount account, URI url, String depth, String body) {
        return send(account, "REPORT", url, depth, body);
    }

    private Answer send(CaldavAccount account, String method, URI url, String depth, String body) {
        var credentials = Base64.getEncoder()
                .encodeToString((account.username() + ":" + account.password()).getBytes(StandardCharsets.UTF_8));
        var request = HttpRequest.newBuilder(url)
                .method(method, BodyPublishers.ofString(body))
                .header("Authorization", "Basic " + credentials)
                .header("Depth", depth)
                .header("Content-Type", "application/xml; charset=utf-8")
                .timeout(properties.timeout())
                .build();
        try {
            var response = httpClient.send(request, BodyHandlers.ofInputStream());
            try (InputStream stream = response.body()) {
                var bytes = stream.readNBytes(MAX_BODY_BYTES + 1);
                if (bytes.length > MAX_BODY_BYTES) {
                    throw new SourceFetchException("The answer of " + account.name() + " is too large", false);
                }
                return new Answer(response.statusCode(), new String(bytes, StandardCharsets.UTF_8),
                        response.headers().firstValue("Retry-After").orElse(null));
            }
        } catch (IOException e) {
            throw new SourceFetchException("Connecting to " + account.name() + " failed", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SourceFetchException("Connecting to " + account.name() + " was interrupted", e);
        }
    }

    private static SourceFetchException failure(CaldavAccount account, Answer response) {
        var message = "The server of " + account.name() + " answered with status " + response.status();
        if (response.status() == TOO_MANY_REQUESTS) {
            return new SourceFetchException(message, retryAfter(response.retryAfter()));
        }
        return new SourceFetchException(message, response.status() == 401 || response.status() == 403);
    }

    /** Retry-After in seconds; a date or nothing is "unknown". */
    private static Duration retryAfter(String value) {
        try {
            return value == null ? Duration.ZERO : Duration.ofSeconds(Math.max(0, Long.parseLong(value.strip())));
        } catch (NumberFormatException e) {
            return Duration.ZERO;
        }
    }

    private Element parse(CaldavAccount account, String body) {
        try {
            return documentBuilderFactory.newDocumentBuilder()
                    .parse(new org.xml.sax.InputSource(new java.io.StringReader(body))).getDocumentElement();
        } catch (ParserConfigurationException | SAXException | IOException e) {
            throw new SourceFetchException("The answer of " + account.name() + " cannot be read", e);
        }
    }

    private static boolean isCollection(CaldavAccount account, String href) {
        return stripSlash(account.url().resolve(href).getPath()).equals(stripSlash(account.url().getPath()));
    }

    private static String stripSlash(String path) {
        return path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
    }

    /** An entry that is gone is answered with the status 404 of the whole response (RFC 6578). */
    private static boolean isNotFound(Element response) {
        return children(response, "status").stream().anyMatch(status -> status.getTextContent().contains(" 404"));
    }

    private static List<Element> children(Element parent, String localName) {
        var result = new ArrayList<Element>();
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && localName.equals(element.getLocalName())) {
                result.add(element);
            }
        }
        return result;
    }

    /** The first descendant (any depth) with the name, in document order. */
    private static Element first(Element parent, String localName) {
        var found = parent.getElementsByTagNameNS("*", localName);
        return found.getLength() == 0 ? null : (Element) found.item(0);
    }

    private static String text(Element element) {
        if (element == null) {
            return null;
        }
        var text = element.getTextContent().strip();
        return text.isEmpty() ? null : text;
    }

    private static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static DocumentBuilderFactory secureFactory() {
        return secure(DocumentBuilderFactory.newInstance());
    }

    static DocumentBuilderFactory secure(DocumentBuilderFactory factory) {
        try {
            factory.setNamespaceAware(true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            return factory;
        } catch (ParserConfigurationException e) {
            throw new IllegalStateException("The XML parser cannot be configured securely", e);
        }
    }

    private record Answer(int status, String body, String retryAfter) {
    }
}
