package de.kirchrath.andy.mail.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.mail.config.MailProperties;
import de.kirchrath.andy.mail.exception.MailFileException;
import de.kirchrath.andy.mail.services.TimeProvider;

class EmailFileParserTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 11, 29, 12, 0, 0, 0, ZoneOffset.ofHours(1));

    private final EmailFileParser parser = parser(100);

    private static EmailFileParser parser(int maxTextLength) {
        return new EmailFileParser(
                new TimeProvider() {
                    @Override
                    public OffsetDateTime now() {
                        return NOW;
                    }
                },
                new MailProperties(Duration.ofMinutes(1), maxTextLength, Map.of(), null, Map.of(), Map.of()));
    }

    @Test
    void thatAFileWithAllHeadersShouldResultIntoTheEmail() {
        // given
        var content = """
                Message-Id: <abc@outlook.test>
                from: Jürgen Müller <j@andy.test>
                To: Andy <andy@andy.test>
                TO: other@andy.test
                Subject: Invoice: 4711
                Date: 2026-11-28T09:30:00+01:00
                Attachment: invoice.pdf
                X-Unknown: ignored
                Empty:

                Pay it
                by Friday
                """;

        // when
        var email = parser.parse(content.getBytes(StandardCharsets.UTF_8));

        // then
        assertThat(email.messageId()).isEqualTo("<abc@outlook.test>");
        assertThat(email.sender()).isEqualTo("Jürgen Müller <j@andy.test>");
        assertThat(email.recipients()).containsExactly("Andy <andy@andy.test>", "other@andy.test");
        assertThat(email.subject()).isEqualTo("Invoice: 4711");
        assertThat(email.sentDate()).hasToString("2026-11-28T09:30+01:00");
        assertThat(email.receivedDate()).isEqualTo(email.sentDate());
        assertThat(email.text()).isEqualTo("Pay it\nby Friday");
        assertThat(email.textTruncated()).isFalse();
        assertThat(email.attachments()).singleElement().satisfies(attachment -> {
            assertThat(attachment.name()).isEqualTo("invoice.pdf");
            assertThat(attachment.contentType()).isEqualTo("application/octet-stream");
        });
    }

    @Test
    void thatAFileWithoutHeadersAndWithWindowsLineBreaksShouldResultIntoJustTheText() {
        // when
        var email = parser.parse("﻿\r\nHello\r\nAndy".getBytes(StandardCharsets.UTF_8));

        // then
        assertThat(email.messageId()).isNull();
        assertThat(email.sender()).isNull();
        assertThat(email.recipients()).isEmpty();
        assertThat(email.sentDate()).isNull();
        assertThat(email.receivedDate()).isEqualTo(NOW);
        assertThat(email.text()).isEqualTo("Hello\nAndy");
    }

    @Test
    void thatAFileWithHeadersOnlyShouldResultIntoAnEmptyText() {
        // when
        var email = parser.parse("Subject: Only header".getBytes(StandardCharsets.UTF_8));

        // then
        assertThat(email.subject()).isEqualTo("Only header");
        assertThat(email.text()).isEmpty();
    }

    @Test
    void thatALongTextShouldResultIntoATruncatedText() {
        // when
        var email = parser(10).parse("\n12345678901234".getBytes(StandardCharsets.UTF_8));

        // then
        assertThat(email.text()).isEqualTo("1234567890");
        assertThat(email.textTruncated()).isTrue();
    }

    @Test
    void thatAHeaderLineWithoutNameShouldResultIntoAnException() {
        // when / then
        assertThatThrownBy(() -> parser.parse("no header here\n\ntext".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(MailFileException.class)
                .hasMessageContaining("line 1");
    }

    @Test
    void thatAWrongDateShouldResultIntoAnException() {
        // when / then
        assertThatThrownBy(() -> parser.parse("Date: yesterday\n\ntext".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(MailFileException.class)
                .hasMessageContaining("yesterday");
    }
}
