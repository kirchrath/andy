package de.kirchrath.andy.source.converter;

import java.util.List;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.source.data.entity.Source;
import de.kirchrath.andy.source.data.entity.SourceType;
import de.kirchrath.andy.source.dto.SourceCreateDto;
import de.kirchrath.andy.source.dto.SourceDto;
import de.kirchrath.andy.source.dto.SourceUpdateDto;

@Component
public class SourceConverter {

    static final int DEFAULT_PORT = 993;
    static final String DEFAULT_MAILBOX = "INBOX";
    static final String GMAIL_HOST = "imap.gmail.com";
    static final String MICROSOFT_HOST = "outlook.office365.com";

    private final SourceMapper mapper;

    public SourceConverter(SourceMapper mapper) {
        this.mapper = mapper;
    }

    /** The password is set separately, encrypted. */
    public Source fromCreate(SourceCreateDto create, String owner) {
        var source = Source.builder()
                .owner(owner)
                .type(mapper.toEntity(create.type()))
                .name(create.name().strip())
                .username(create.username().strip())
                .since(create.since())
                .build();
        return withExclusions(withTarget(source, create.host(), create.url(), create.port(), create.mailbox()),
                create.excludedSenders(), create.excludedSubjects(), create.excludedTexts());
    }

    public Source applyUpdate(Source source, SourceUpdateDto update) {
        return withExclusions(withTarget(source.toBuilder()
                .name(update.name().strip())
                .username(update.username().strip())
                .build(), update.host(), update.url(), update.port(), update.mailbox()),
                update.excludedSenders(), update.excludedSubjects(), update.excludedTexts());
    }

    public SourceDto toDto(Source source, long skippedMails) {
        return mapper.toDto(source, skippedMails);
    }

    /** Only a mail source has exclusions; the texts are stripped, blanks and duplicates (case ignored) dropped. */
    private static Source withExclusions(Source source, List<String> senders, List<String> subjects, List<String> texts) {
        var mail = source.type().isMail();
        return source.toBuilder()
                .excludedSenders(mail ? clean(senders) : List.of())
                .excludedSubjects(mail ? clean(subjects) : List.of())
                .excludedTexts(mail ? clean(texts) : List.of())
                .build();
    }

    private static List<String> clean(List<String> values) {
        if (values == null) {
            return List.of();
        }
        var seen = new java.util.LinkedHashMap<String, String>();
        values.stream().filter(java.util.Objects::nonNull).map(String::strip).filter(value -> !value.isEmpty())
                .forEach(value -> seen.putIfAbsent(value.toLowerCase(java.util.Locale.ROOT), value));
        return List.copyOf(seen.values());
    }

    /** A mail source keeps host, port and mailbox (those of Gmail and Microsoft are fixed), a calendar source its address; the rest is dropped. */
    private static Source withTarget(Source source, String host, String url, Integer port, String mailbox) {
        if (!source.type().isMail()) {
            var address = source.type().usesUrl() ? blankToNull(url) : null;
            return source.toBuilder().url(address).host(null).port(null).mailbox(null).build();
        }
        var fixedHost = source.type() == SourceType.MAIL_GMAIL ? GMAIL_HOST
                : source.type() == SourceType.MAIL_MICROSOFT ? MICROSOFT_HOST : blankToNull(host);
        return source.toBuilder().url(null).host(fixedHost).port(source.type().isOAuth() ? DEFAULT_PORT : portOf(port))
                .mailbox(mailboxOf(mailbox)).build();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static Integer portOf(Integer port) {
        return port == null ? DEFAULT_PORT : port;
    }

    private static String mailboxOf(String mailbox) {
        return mailbox == null || mailbox.isBlank() ? DEFAULT_MAILBOX : mailbox.strip();
    }
}
