package de.kirchrath.andy.source.outbound;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.TimeProvider;
import de.kirchrath.andy.source.config.SourceProperties;
import jakarta.mail.Address;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

/**
 * Reads the parts of an email the analysis uses: sender, recipients, subject, time, the names of the attachments and the
 * text (plain text preferred). The attachments themselves are not read.
 */
@Component
public class EmailParser {

    private static final String SEPARATOR = ", ";

    private final HtmlTextConverter htmlTextConverter;
    private final TimeProvider timeProvider;
    private final SourceProperties properties;

    public EmailParser(HtmlTextConverter htmlTextConverter, TimeProvider timeProvider, SourceProperties properties) {
        this.htmlTextConverter = htmlTextConverter;
        this.timeProvider = timeProvider;
        this.properties = properties;
    }

    public FetchedMail parse(long uid, MimeMessage message) throws MessagingException, IOException {
        var content = new Content();
        collect(message, content);
        var from = first(message.getFrom());
        var subject = message.getSubject();
        var received = message.getReceivedDate() == null ? timeProvider.now()
                : timeProvider.atServerOffset(message.getReceivedDate().toInstant());
        var lines = new ArrayList<String>();
        if (from != null) {
            lines.add("From: " + from);
        }
        lines.add("To: " + String.join(SEPARATOR, all(message.getAllRecipients())));
        if (subject != null) {
            lines.add("Subject: " + subject);
        }
        lines.add("Received: " + received);
        if (!content.attachments.isEmpty()) {
            lines.add("Attachments: " + String.join(SEPARATOR, content.attachments));
        }
        lines.add("");
        var text = content.text();
        lines.add(text.length() > properties.maxTextLength() ? text.substring(0, properties.maxTextLength()) : text);
        return new FetchedMail(uid, from, subject, lines.stream().collect(Collectors.joining("\n")));
    }

    private void collect(Part part, Content content) throws MessagingException, IOException {
        if (part.isMimeType("multipart/*")) {
            var multipart = (Multipart) part.getContent();
            for (var index = 0; index < multipart.getCount(); index++) {
                collect(multipart.getBodyPart(index), content);
            }
        } else if (Part.ATTACHMENT.equalsIgnoreCase(part.getDisposition()) || part.getFileName() != null) {
            content.attachments.add(part.getFileName() == null ? part.getContentType() : part.getFileName());
        } else if (part.isMimeType("text/plain") && content.plain == null) {
            content.plain = (String) part.getContent();
        } else if (part.isMimeType("text/html") && content.html == null) {
            content.html = (String) part.getContent();
        }
    }

    private static String first(Address[] addresses) {
        var all = all(addresses);
        return all.isEmpty() ? null : all.getFirst();
    }

    private static List<String> all(Address[] addresses) {
        var result = new ArrayList<String>();
        if (addresses != null) {
            for (var address : addresses) {
                result.add(display((InternetAddress) address));
            }
        }
        return result;
    }

    /** "Name <address>" without the quotes and encodings of the header, or just the address. */
    private static String display(InternetAddress address) {
        var personal = address.getPersonal();
        return personal == null ? address.getAddress() : personal + " <" + address.getAddress() + ">";
    }

    private final class Content {

        private final List<String> attachments = new ArrayList<>();
        private String plain;
        private String html;

        private String text() {
            if (plain != null) {
                return plain.strip();
            }
            return html == null ? "" : htmlTextConverter.toText(html);
        }
    }
}
