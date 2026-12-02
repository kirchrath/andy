package de.kirchrath.andy.mail.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Properties;

import org.apache.poi.poifs.filesystem.POIFSFileSystem;
import org.junit.jupiter.api.Test;

import de.kirchrath.andy.mail.config.MailProperties;
import de.kirchrath.andy.mail.exception.MailFileException;
import de.kirchrath.andy.mail.services.HtmlTextConverter;
import de.kirchrath.andy.mail.services.MailSessionProvider;
import de.kirchrath.andy.mail.services.TimeProvider;
import jakarta.mail.Message;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

class UploadedMailParserTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 11, 26, 12, 0, 0, 0, ZoneOffset.ofHours(1));
    private static final int MAX_TEXT_LENGTH = 40;

    private final TimeProvider timeProvider = new TimeProvider() {
        @Override
        public OffsetDateTime now() {
            return NOW;
        }
    };
    private final MailProperties properties =
            new MailProperties(Duration.ofMinutes(1), MAX_TEXT_LENGTH, Map.of(), null, Map.of(), null);
    private final UploadedMailParser parser = new UploadedMailParser(
            new EmailParser(new HtmlTextConverter(), timeProvider, properties),
            new MailSessionProvider(properties),
            new HtmlTextConverter(),
            timeProvider,
            properties);

    private static byte[] eml(String subject, String text) throws Exception {
        var message = new MimeMessage(Session.getInstance(new Properties()));
        message.setFrom(new InternetAddress("billing@power.test", "Power company"));
        message.setRecipients(Message.RecipientType.TO, "andy@andy.test");
        message.setSubject(subject);
        message.setText(text);
        message.saveChanges();
        var out = new ByteArrayOutputStream();
        message.writeTo(out);
        return out.toByteArray();
    }

    /** An Outlook message with the given streams: (name of the stream without the type, text) pairs. */
    private static byte[] msg(String... tagsAndValues) throws Exception {
        var fs = new POIFSFileSystem();
        fs.createDocument(new ByteArrayInputStream(new byte[32]), "__properties_version1.0");
        for (var index = 0; index < tagsAndValues.length; index += 2) {
            fs.createDocument(
                    new ByteArrayInputStream(tagsAndValues[index + 1].getBytes(StandardCharsets.UTF_16LE)),
                    "__substg1.0_" + tagsAndValues[index] + "001F");
        }
        var out = new ByteArrayOutputStream();
        fs.writeFilesystem(out);
        return out.toByteArray();
    }

    @Test
    void thatAnEmlFileShouldResultIntoItsHeaderAndText() throws Exception {
        // when
        var email = parser.parse("Invoice.EML", eml("Invoice", "Please pay 42 EUR"));

        // then
        assertThat(email.subject()).isEqualTo("Invoice");
        assertThat(email.sender()).isEqualTo("Power company <billing@power.test>");
        assertThat(email.recipients()).containsExactly("andy@andy.test");
        assertThat(email.text()).isEqualTo("Please pay 42 EUR");
    }

    @Test
    void thatAnOutlookMessageShouldResultIntoItsHeaderTextAndTransportHeaders() throws Exception {
        // given
        var content = msg(
                "0037", "Invoice",
                "1000", "Please pay 42 EUR by Friday.",
                "0C1A", "Power company <billing@power.test>",
                "007D", "Message-ID: <abc@power.test>\nDate: Thu, 26 Nov 2026 10:00:00 +0100\nSubject: Invoice");

        // when
        var email = parser.parse("invoice.msg", content);

        // then
        assertThat(email.subject()).isEqualTo("Invoice");
        assertThat(email.text()).isEqualTo("Please pay 42 EUR by Friday.");
        assertThat(email.sender()).isEqualTo("Power company <billing@power.test>");
        assertThat(email.messageId()).isEqualTo("<abc@power.test>");
        assertThat(email.sentDate()).isEqualTo(OffsetDateTime.parse("2026-11-26T10:00:00+01:00"));
        assertThat(email.recipients()).isEmpty();
        assertThat(email.attachments()).isEmpty();
    }

    private static void document(org.apache.poi.poifs.filesystem.DirectoryEntry directory, String name, byte[] content)
            throws Exception {
        directory.createDocument(name, new ByteArrayInputStream(content));
    }

    @Test
    void thatRecipientsAndAttachmentsOfAnOutlookMessageShouldBeListed() throws Exception {
        // given
        var fs = new POIFSFileSystem();
        fs.createDocument(new ByteArrayInputStream(new byte[32]), "__properties_version1.0");
        var recipient = fs.getRoot().createDirectory("__recip_version1.0_#00000000");
        document(recipient, "__substg1.0_3003001F", "andy@andy.test".getBytes(StandardCharsets.UTF_16LE));
        document(recipient, "__properties_version1.0", new byte[8]);
        var longName = fs.getRoot().createDirectory("__attach_version1.0_#00000000");
        document(longName, "__substg1.0_3707001F", "invoice.pdf".getBytes(StandardCharsets.UTF_16LE));
        document(longName, "__substg1.0_37010102", new byte[] {1, 2, 3});
        document(longName, "__properties_version1.0", new byte[8]);
        var shortName = fs.getRoot().createDirectory("__attach_version1.0_#00000001");
        document(shortName, "__substg1.0_3704001F", "NOTE~1.TXT".getBytes(StandardCharsets.UTF_16LE));
        document(shortName, "__properties_version1.0", new byte[8]);
        var withoutName = fs.getRoot().createDirectory("__attach_version1.0_#00000002");
        document(withoutName, "__properties_version1.0", new byte[8]);
        var out = new ByteArrayOutputStream();
        fs.writeFilesystem(out);

        // when
        var email = parser.parse("with-parts.msg", out.toByteArray());

        // then
        assertThat(email.recipients()).containsExactly("andy@andy.test");
        assertThat(email.attachments()).containsExactly(
                new FetchedAttachment("invoice.pdf", "application/octet-stream", 3L),
                new FetchedAttachment("NOTE~1.TXT", "application/octet-stream", null),
                new FetchedAttachment(null, "application/octet-stream", null));
    }

    @Test
    void thatAnOutlookMessageWithoutTextShouldUseTheHtmlAndALongTextShouldBeCut() throws Exception {
        // given
        var html = msg("1013", "<p>Hello <b>world</b></p>");
        var longText = msg("1000", "x".repeat(MAX_TEXT_LENGTH + 10));

        // when
        var fromHtml = parser.parse("a.msg", html);
        var cut = parser.parse("b.msg", longText);

        // then
        assertThat(fromHtml.text()).contains("Hello").contains("world");
        assertThat(cut.textTruncated()).isTrue();
        assertThat(cut.text()).hasSize(MAX_TEXT_LENGTH);
    }

    @Test
    void thatAnOutlookMessageWithoutAnythingShouldResultIntoAnEmptyEmailReceivedNow() throws Exception {
        // when
        var email = parser.parse("empty.msg", msg());

        // then
        assertThat(email.subject()).isNull();
        assertThat(email.text()).isEmpty();
        assertThat(email.sender()).isNull();
        assertThat(email.messageId()).isNull();
        assertThat(email.sentDate()).isNull();
        assertThat(email.receivedDate()).isEqualTo(NOW);
    }

    @Test
    void thatABlankSenderAndAnUnreadableDateShouldBeLeftOut() throws Exception {
        // given
        var content = msg("0C1A", " ", "007D", "Date: yesterday");

        // when
        var email = parser.parse("odd.msg", content);

        // then
        assertThat(email.sender()).isNull();
        assertThat(email.sentDate()).isNull();
    }

    @Test
    void thatOtherFilesAndBrokenMessagesShouldBeRefused() {
        // when / then
        assertThatThrownBy(() -> parser.parse("notes.txt", new byte[] {1}))
                .isInstanceOf(MailFileException.class)
                .hasMessageContaining("neither");
        assertThatThrownBy(() -> parser.parse(null, new byte[] {1})).isInstanceOf(MailFileException.class);
        assertThatThrownBy(() -> parser.parse("broken.msg", "not an outlook file".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(MailFileException.class)
                .hasMessageContaining("cannot be read");
    }
}
