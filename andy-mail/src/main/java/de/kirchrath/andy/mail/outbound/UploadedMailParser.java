package de.kirchrath.andy.mail.outbound;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.apache.poi.hsmf.MAPIMessage;
import org.apache.poi.hsmf.exceptions.ChunkNotFoundException;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.mail.config.MailProperties;
import de.kirchrath.andy.mail.exception.MailFileException;
import de.kirchrath.andy.mail.services.HtmlTextConverter;
import de.kirchrath.andy.mail.services.MailSessionProvider;
import de.kirchrath.andy.mail.services.TimeProvider;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

/** Reads an email file the user dropped into the user interface: {@code .eml} (MIME) or {@code .msg} (Outlook). */
@Component
public class UploadedMailParser {

    private static final String EML = ".eml";
    private static final String MSG = ".msg";
    private static final String OCTET_STREAM = "application/octet-stream";
    private static final Pattern MESSAGE_ID = Pattern.compile("(?im)^Message-ID:\\s*(.+)$");
    private static final Pattern DATE = Pattern.compile("(?im)^Date:\\s*(.+)$");

    private final EmailParser emailParser;
    private final MailSessionProvider mailSessionProvider;
    private final HtmlTextConverter htmlTextConverter;
    private final TimeProvider timeProvider;
    private final MailProperties mailProperties;

    public UploadedMailParser(
            EmailParser emailParser,
            MailSessionProvider mailSessionProvider,
            HtmlTextConverter htmlTextConverter,
            TimeProvider timeProvider,
            MailProperties mailProperties) {
        this.emailParser = emailParser;
        this.mailSessionProvider = mailSessionProvider;
        this.htmlTextConverter = htmlTextConverter;
        this.timeProvider = timeProvider;
        this.mailProperties = mailProperties;
    }

    /** @throws MailFileException if the file is not an email of a known format or cannot be read */
    public FetchedEmail parse(String filename, byte[] content) {
        var name = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        try {
            if (name.endsWith(EML)) {
                return emailParser.parse(0, new MimeMessage(mailSessionProvider.session(), new ByteArrayInputStream(content)));
            }
            if (name.endsWith(MSG)) {
                return outlook(new MAPIMessage(new ByteArrayInputStream(content)));
            }
        } catch (MessagingException | IOException | RuntimeException exception) {
            throw new MailFileException("The file " + filename + " cannot be read as an email", exception);
        }
        throw new MailFileException("The file " + filename + " is neither .eml nor .msg");
    }

    private FetchedEmail outlook(MAPIMessage message) {
        var text = text(message);
        var truncated = text.length() > mailProperties.maxTextLength();
        var sent = sentDate(message);
        var attachments = new ArrayList<FetchedAttachment>();
        for (var attachment : message.getAttachmentFiles()) {
            var name = attachment.getAttachLongFileName() == null
                    ? attachment.getAttachFileName()
                    : attachment.getAttachLongFileName();
            attachments.add(new FetchedAttachment(
                    name == null ? null : name.getValue(),
                    OCTET_STREAM,
                    attachment.getAttachData() == null ? null : (long) attachment.getAttachData().getValue().length));
        }
        return new FetchedEmail(
                0,
                messageId(message),
                sender(message),
                recipients(message),
                subject(message),
                sent,
                sent == null ? timeProvider.now() : sent,
                truncated ? text.substring(0, mailProperties.maxTextLength()) : text,
                truncated,
                List.copyOf(attachments));
    }

    private String subject(MAPIMessage message) {
        try {
            return message.getSubject();
        } catch (ChunkNotFoundException noSubject) {
            return null;
        }
    }

    private String text(MAPIMessage message) {
        try {
            return message.getTextBody().strip();
        } catch (ChunkNotFoundException noPlainText) {
            try {
                return htmlTextConverter.toText(message.getHtmlBody());
            } catch (ChunkNotFoundException noHtml) {
                return "";
            }
        }
    }

    private String sender(MAPIMessage message) {
        try {
            var address = message.getDisplayFrom();
            return address.isBlank() ? null : address;
        } catch (ChunkNotFoundException noSender) {
            return null;
        }
    }

    private List<String> recipients(MAPIMessage message) {
        try {
            return List.of(message.getRecipientEmailAddressList());
        } catch (ChunkNotFoundException noRecipients) {
            return List.of();
        }
    }

    /** The sent date from the transport headers of the message; files without them have none. */
    private OffsetDateTime sentDate(MAPIMessage message) {
        var matcher = DATE.matcher(headers(message));
        if (!matcher.find()) {
            return null;
        }
        try {
            return timeProvider.atServerOffset(
                    ZonedDateTime.parse(matcher.group(1).strip(), DateTimeFormatter.RFC_1123_DATE_TIME).toInstant());
        } catch (DateTimeParseException unreadableDate) {
            return null;
        }
    }

    private String messageId(MAPIMessage message) {
        var matcher = MESSAGE_ID.matcher(headers(message));
        return matcher.find() ? matcher.group(1).strip() : null;
    }

    private String headers(MAPIMessage message) {
        try {
            return String.join("\n", message.getHeaders());
        } catch (ChunkNotFoundException noHeaders) {
            return "";
        }
    }
}
