package de.kirchrath.andy.source.converter;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.source.data.entity.Source;
import de.kirchrath.andy.source.dto.SourceCreateDto;
import de.kirchrath.andy.source.dto.SourceDto;
import de.kirchrath.andy.source.dto.SourceUpdateDto;

@Component
public class SourceConverter {

    static final int DEFAULT_PORT = 993;
    static final String DEFAULT_MAILBOX = "INBOX";

    private final SourceMapper mapper;

    public SourceConverter(SourceMapper mapper) {
        this.mapper = mapper;
    }

    /** The password is set separately, encrypted. */
    public Source fromCreate(SourceCreateDto create, String owner) {
        return Source.builder()
                .owner(owner)
                .type(mapper.toEntity(create.type()))
                .name(create.name().strip())
                .host(create.host().strip())
                .port(portOf(create.port()))
                .username(create.username().strip())
                .mailbox(mailboxOf(create.mailbox()))
                .since(create.since())
                .build();
    }

    public Source applyUpdate(Source source, SourceUpdateDto update) {
        return source.toBuilder()
                .name(update.name().strip())
                .host(update.host().strip())
                .port(portOf(update.port()))
                .username(update.username().strip())
                .mailbox(mailboxOf(update.mailbox()))
                .build();
    }

    public SourceDto toDto(Source source) {
        return mapper.toDto(source);
    }

    private static Integer portOf(Integer port) {
        return port == null ? DEFAULT_PORT : port;
    }

    private static String mailboxOf(String mailbox) {
        return mailbox == null || mailbox.isBlank() ? DEFAULT_MAILBOX : mailbox.strip();
    }
}
