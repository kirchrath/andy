package de.kirchrath.andy.mail.outbound;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.mail.config.MailProperties;
import de.kirchrath.andy.mail.exception.MailFileException;
import de.kirchrath.andy.mail.services.TimeProvider;

/**
 * Reads an email from a text file: header lines {@code Name: value} (names are case-insensitive), an empty line and
 * the text. Known headers are {@code Message-Id}, {@code From}, {@code To} and {@code Attachment} (each may repeat),
 * {@code Subject} and {@code Date} (ISO-8601 with offset); unknown headers are ignored.
 */
@Component
public class EmailFileParser {

    private static final String OCTET_STREAM = "application/octet-stream";

    private final TimeProvider timeProvider;
    private final MailProperties mailProperties;

    public EmailFileParser(TimeProvider timeProvider, MailProperties mailProperties) {
        this.timeProvider = timeProvider;
        this.mailProperties = mailProperties;
    }

    public FetchedEmail parse(byte[] content) {
        var lines = new String(content, StandardCharsets.UTF_8).replace("\r\n", "\n").replace('\r', '\n')
                .replace("﻿", "").split("\n", -1);
        String messageId = null;
        String sender = null;
        String subject = null;
        OffsetDateTime sentDate = null;
        var recipients = new ArrayList<String>();
        var attachments = new ArrayList<FetchedAttachment>();
        var index = 0;
        for (; index < lines.length && !lines[index].isBlank(); index++) {
            var line = lines[index];
            var colon = line.indexOf(':');
            if (colon <= 0) {
                throw new MailFileException("Header line " + (index + 1) + " has no name");
            }
            var value = line.substring(colon + 1).strip();
            if (value.isEmpty()) {
                continue;
            }
            switch (line.substring(0, colon).strip().toLowerCase(Locale.ROOT)) {
                case "message-id" -> messageId = value;
                case "from" -> sender = value;
                case "to" -> recipients.add(value);
                case "subject" -> subject = value;
                case "date" -> sentDate = date(value);
                case "attachment" -> attachments.add(new FetchedAttachment(value, OCTET_STREAM, null));
                default -> {
                    // unknown headers are ignored, so the format can grow
                }
            }
        }
        var text = String.join("\n", List.of(lines).subList(Math.min(index + 1, lines.length), lines.length)).strip();
        var truncated = text.length() > mailProperties.maxTextLength();
        return new FetchedEmail(
                0,
                messageId,
                sender,
                List.copyOf(recipients),
                subject,
                sentDate,
                sentDate == null ? timeProvider.now() : sentDate,
                truncated ? text.substring(0, mailProperties.maxTextLength()) : text,
                truncated,
                List.copyOf(attachments));
    }

    private OffsetDateTime date(String value) {
        try {
            return OffsetDateTime.parse(value);
        } catch (DateTimeParseException exception) {
            throw new MailFileException("Date is not ISO-8601 with offset: " + value, exception);
        }
    }
}
