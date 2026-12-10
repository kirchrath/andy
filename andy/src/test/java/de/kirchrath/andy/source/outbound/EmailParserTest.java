package de.kirchrath.andy.source.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Date;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.platform.api.InputAttachments;
import de.kirchrath.andy.platform.api.TimeProvider;
import de.kirchrath.andy.source.config.SourceProperties;
import jakarta.mail.Message;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;

class EmailParserTest {

    /** Keeps nothing; only tells the largest file. */
    private record Attachments(long maxSize) implements InputAttachments {

        @Override
        public void add(UUID inputId, String fileName, byte[] content) {
        }
    }

    private final EmailParser parser = new EmailParser(new HtmlTextConverter(), new TimeProvider(),
            new SourceProperties(true, 5, 50, 20, Duration.ofSeconds(1), Duration.ofMinutes(1), Duration.ofHours(1), Duration.ofDays(1), Map.of()),
            new Attachments(10));
    private final Session session = Session.getInstance(new Properties());

    @Test
    void thatAPlainTextEmailShouldResultIntoTheHeaderLinesAndTheText() throws Exception {
        // given
        var message = new MimeMessage(session);
        message.setFrom(new InternetAddress("sender@andy.test", "Sender"));
        message.setRecipients(Message.RecipientType.TO, "a@andy.test,b@andy.test");
        message.setSubject("Hello");
        message.setText(" Short text ");
        message.setSentDate(new Date());
        message.saveChanges();

        // when
        var mail = parser.parse(7, message);

        // then
        assertThat(mail.uid()).isEqualTo(7);
        assertThat(mail.from()).isEqualTo("Sender <sender@andy.test>");
        assertThat(mail.subject()).isEqualTo("Hello");
        assertThat(mail.text()).startsWith("From: Sender <sender@andy.test>\nTo: a@andy.test, b@andy.test\nSubject: Hello\nReceived: ")
                .endsWith("\n\nShort text").doesNotContain("Attachments");
    }

    @Test
    void thatAnEmailWithoutSenderSubjectAndRecipientsShouldResultIntoAMinimalHeader() throws Exception {
        // given
        var message = new MimeMessage(session);
        message.setText("x".repeat(30));
        message.saveChanges();

        // when
        var mail = parser.parse(1, message);

        // then
        assertThat(mail.from()).isNull();
        assertThat(mail.subject()).isNull();
        assertThat(mail.text()).startsWith("To: \nReceived: ").endsWith("\n\n" + "x".repeat(20));
    }

    @Test
    void thatAnHtmlEmailWithAttachmentsShouldResultIntoTextAndTheNamesOfTheAttachments() throws Exception {
        // given
        var message = new MimeMessage(session);
        var content = new MimeMultipart();
        var html = new MimeBodyPart();
        html.setContent("<p>Hello&nbsp;<b>world</b></p><p>Second</p>", "text/html; charset=UTF-8");
        content.addBodyPart(html);
        var secondHtml = new MimeBodyPart();
        secondHtml.setContent("<p>Ignored</p>", "text/html; charset=UTF-8");
        content.addBodyPart(secondHtml);
        var named = new MimeBodyPart();
        named.setContent("data", "application/pdf");
        named.setDisposition("inline");
        named.setFileName("invoice.pdf");
        content.addBodyPart(named);
        var unnamed = new MimeBodyPart();
        unnamed.setContent("data", "image/png");
        unnamed.setDisposition("attachment");
        content.addBodyPart(unnamed);
        message.setContent(content);
        message.saveChanges();
        var parserWithRoom = new EmailParser(new HtmlTextConverter(), new TimeProvider(),
                new SourceProperties(true, 5, 50, 1000, Duration.ofSeconds(1), Duration.ofMinutes(1), Duration.ofHours(1), Duration.ofDays(1), Map.of()), new Attachments(10));

        // when
        var mail = parserWithRoom.parse(2, message);

        // then
        assertThat(mail.text()).contains("Attachments: invoice.pdf, image/png").endsWith("\n\nHello world\nSecond")
                .doesNotContain("Ignored");
        assertThat(mail.attachments()).as("a file that cannot be read is left out").isEmpty();
    }

    @Test
    void thatPlainTextShouldBePreferredToHtmlAndASecondPlainPartIgnored() throws Exception {
        // given
        var message = new MimeMessage(session);
        var content = new MimeMultipart("alternative");
        for (var text : new String[] {"First", "Second"}) {
            var part = new MimeBodyPart();
            part.setText(text);
            content.addBodyPart(part);
        }
        var html = new MimeBodyPart();
        html.setContent("<p>Html</p>", "text/html");
        content.addBodyPart(html);
        var other = new MimeBodyPart();
        other.setContent("<xml/>", "application/xml");
        content.addBodyPart(other);
        message.setContent(content);
        message.saveChanges();

        // when
        var mail = parser.parse(3, message);

        // then
        assertThat(mail.text()).endsWith("\n\nFirst");
    }

    @Test
    void thatAnEmailWithoutTextShouldResultIntoAnEmptyText() throws Exception {
        // given
        var message = new MimeMessage(session);
        var content = new MimeMultipart();
        var other = new MimeBodyPart();
        other.setContent("<xml/>", "application/xml");
        content.addBodyPart(other);
        message.setContent(content);
        message.saveChanges();

        // when / then
        assertThat(parser.parse(4, message).text()).endsWith("\n");
    }

    private MimeBodyPart file(String name, String type, byte[] bytes) throws Exception {
        var part = new MimeBodyPart();
        part.setDataHandler(new jakarta.activation.DataHandler(new jakarta.mail.util.ByteArrayDataSource(bytes, type)));
        if (name != null) {
            part.setFileName(name);
        }
        part.setDisposition("attachment");
        return part;
    }

    @Test
    void thatOnlyPdfFilesThatFitShouldBeReadAsAttachments() throws Exception {
        // given
        var message = new MimeMessage(session);
        var content = new MimeMultipart();
        var text = new MimeBodyPart();
        text.setText("Hello");
        content.addBodyPart(text);
        content.addBodyPart(file("invoice.pdf", "application/pdf", new byte[] {1, 2}));
        content.addBodyPart(file("Scan.PDF", "application/octet-stream", new byte[] {3}));
        content.addBodyPart(file(null, "application/pdf", new byte[] {4}));
        content.addBodyPart(file("logo.png", "image/png", new byte[] {5}));
        content.addBodyPart(file("big.pdf", "application/pdf", new byte[11]));
        content.addBodyPart(file("empty.pdf", "application/pdf", new byte[0]));
        message.setContent(content);
        message.saveChanges();

        // when
        var mail = parser.parse(3, message);

        // then
        assertThat(mail.attachments()).extracting(FetchedAttachment::fileName).containsExactly("invoice.pdf", "Scan.PDF", "attachment.pdf");
        assertThat(mail.attachments().getFirst().content()).containsExactly(1, 2);
    }

    @Test
    void thatTheSizeOfAReceivedFileShouldDecideWithoutReadingIt() throws Exception {
        // given
        var message = new MimeMessage(session);
        var content = new MimeMultipart();
        content.addBodyPart(file("big.pdf", "application/pdf", new byte[11]));
        content.addBodyPart(file("small.pdf", "application/pdf", new byte[] {1}));
        message.setContent(content);
        message.saveChanges();
        var bytes = new java.io.ByteArrayOutputStream();
        message.writeTo(bytes);
        var received = new MimeMessage(session, new java.io.ByteArrayInputStream(bytes.toByteArray()));

        // when
        var mail = parser.parse(4, received);

        // then
        assertThat(mail.attachments()).extracting(FetchedAttachment::fileName).containsExactly("small.pdf");
    }
}
