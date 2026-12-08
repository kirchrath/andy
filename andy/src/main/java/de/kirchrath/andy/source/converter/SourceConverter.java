package de.kirchrath.andy.source.converter;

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
        return withTarget(source, create.host(), create.url(), create.port(), create.mailbox());
    }

    public Source applyUpdate(Source source, SourceUpdateDto update) {
        return withTarget(source.toBuilder()
                .name(update.name().strip())
                .username(update.username().strip())
                .build(), update.host(), update.url(), update.port(), update.mailbox());
    }

    public SourceDto toDto(Source source) {
        return mapper.toDto(source);
    }

    /** A mail source keeps host, port and mailbox (those of Gmail and Microsoft are fixed), a calendar source its address; the rest is dropped. */
    private static Source withTarget(Source source, String host, String url, Integer port, String mailbox) {
        if (source.type().isCalendar()) {
            var address = source.type() == SourceType.CALENDAR_CALDAV ? blankToNull(url) : null;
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
