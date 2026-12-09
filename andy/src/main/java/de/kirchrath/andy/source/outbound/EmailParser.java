package de.kirchrath.andy.source.outbound;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.InputAttachments;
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
 * text (plain text preferred). Of the attachments only PDF files that fit into the limit of the tenant are read.
 */
@Component
public class EmailParser {

    private static final Logger LOG = LoggerFactory.getLogger(EmailParser.class);
    private static final String SEPARATOR = ", ";

    private final HtmlTextConverter htmlTextConverter;
    private final TimeProvider timeProvider;
    private final SourceProperties properties;
    private final InputAttachments inputAttachments;

    public EmailParser(HtmlTextConverter htmlTextConverter, TimeProvider timeProvider, SourceProperties properties,
            InputAttachments inputAttachments) {
        this.htmlTextConverter = htmlTextConverter;
        this.timeProvider = timeProvider;
        this.properties = properties;
        this.inputAttachments = inputAttachments;
    }

    public FetchedMail parse(long uid, MimeMessage message) throws MessagingException, IOException {
        var content = new Content(inputAttachments.maxSize());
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
        return new FetchedMail(uid, from, subject, lines.stream().collect(Collectors.joining("\n")),
                List.copyOf(content.files));
    }

    private void collect(Part part, Content content) throws MessagingException, IOException {
        if (part.isMimeType("multipart/*")) {
            var multipart = (Multipart) part.getContent();
            for (var index = 0; index < multipart.getCount(); index++) {
                collect(multipart.getBodyPart(index), content);
            }
        } else if (Part.ATTACHMENT.equalsIgnoreCase(part.getDisposition()) || part.getFileName() != null) {
            content.attachments.add(part.getFileName() == null ? part.getContentType() : part.getFileName());
            content.addFile(part);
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
        private final List<FetchedAttachment> files = new ArrayList<>();
        private final long maxFileSize;
        private String plain;
        private String html;

        private Content(long maxFileSize) {
            this.maxFileSize = maxFileSize;
        }

        /** A PDF file that fits; the size of a part is -1 if the server does not tell it, then the content decides. */
        private void addFile(Part part) throws MessagingException {
            var name = part.getFileName();
            var pdf = part.isMimeType("application/pdf") || name != null && name.toLowerCase(Locale.ROOT).endsWith(".pdf");
            if (!pdf || part.getSize() > maxFileSize) {
                return;
            }
            try (var input = part.getInputStream()) {
                var bytes = input.readNBytes((int) Math.min(maxFileSize, Integer.MAX_VALUE - 1) + 1);
                if (bytes.length > 0 && bytes.length <= maxFileSize) {
                    files.add(new FetchedAttachment(name == null ? "attachment.pdf" : name, bytes));
                }
            } catch (IOException e) {
                // A file that cannot be read is left out; the email is still read.
                LOG.warn("An attachment of an email could not be read", e);
            }
        }

        private String text() {
            if (plain != null) {
                return plain.strip();
            }
            return html == null ? "" : htmlTextConverter.toText(html);
        }
    }
}
