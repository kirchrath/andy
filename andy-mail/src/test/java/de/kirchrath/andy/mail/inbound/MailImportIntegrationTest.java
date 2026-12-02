package de.kirchrath.andy.mail.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayOutputStream;
import java.util.Properties;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import de.kirchrath.andy.mail.config.GreenMailConfig;
import de.kirchrath.andy.mail.config.TestcontainersConfig;
import de.kirchrath.andy.mail.data.entity.LifeArea;
import de.kirchrath.andy.mail.data.repository.EmailRepository;
import de.kirchrath.andy.mail.data.repository.MailboxRepository;
import jakarta.mail.Message;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;

@SpringBootTest(properties = {
    "andy.mode=local",
    "andy.security.local-token=t0k",
    "spring.autoconfigure.exclude=org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration",
    "app.mail.poll-interval=1h"
})
@AutoConfigureMockMvc
@Import({TestcontainersConfig.class, GreenMailConfig.class})
class MailImportIntegrationTest {

    private static final String BEARER = "Bearer t0k";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EmailRepository emailRepository;

    @Autowired
    private MailboxRepository mailboxRepository;

    @BeforeEach
    void clean() {
        emailRepository.deleteAll();
        mailboxRepository.deleteAll();
    }

    private static MockMultipartFile eml(String filename, String subject, String messageId) throws Exception {
        var message = new MimeMessage(Session.getInstance(new Properties())) {
            @Override
            protected void updateMessageID() throws jakarta.mail.MessagingException {
                setHeader("Message-ID", messageId);
            }
        };
        message.setFrom("billing@power.test");
        message.setRecipients(Message.RecipientType.TO, "andy@andy.test");
        message.setSubject(subject);
        message.setText("Please pay 42 EUR");
        message.saveChanges();
        var out = new ByteArrayOutputStream();
        message.writeTo(out);
        return new MockMultipartFile("files", filename, "message/rfc822", out.toByteArray());
    }

    @Test
    void thatWithoutTokenTheAnswerShouldBe401() throws Exception {
        mockMvc.perform(multipart("/emails/files").file(eml("a.eml", "A", "<a@x>")).param("area", "WORK"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void thatDroppedEmailsShouldBeTakenOverOnceWithTheChosenAreaAndUnreadableFilesShouldBeNamed() throws Exception {
        // given
        var request = multipart("/emails/files")
                .file(eml("invoice.eml", "Invoice", "<invoice@power.test>"))
                .file(new MockMultipartFile("files", "notes.txt", "text/plain", "hello".getBytes()))
                .param("area", "WORK")
                .header("Authorization", BEARER);

        // when / then
        mockMvc.perform(request)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imported").value(1))
                .andExpect(jsonPath("$.alreadyKnown").value(0))
                .andExpect(jsonPath("$.failed[0]").value("notes.txt"));
        var emails = emailRepository.findAll();
        assertThat(emails).singleElement().satisfies(email -> {
            assertThat(email.area()).isEqualTo(LifeArea.WORK);
            assertThat(email.subject()).isEqualTo("Invoice");
        });

        // when: the same email again, and another one
        mockMvc.perform(multipart("/emails/files")
                        .file(eml("again.eml", "Invoice", "<invoice@power.test>"))
                        .file(eml("other.eml", "Other", "<other@power.test>"))
                        .param("area", "PERSONAL")
                        .header("Authorization", BEARER))
                .andExpect(jsonPath("$.imported").value(1))
                .andExpect(jsonPath("$.alreadyKnown").value(1))
                .andExpect(jsonPath("$.failed").isEmpty());

        // then
        assertThat(emailRepository.findAll()).hasSize(2);
        assertThat(mailboxRepository.findByAccount("dropped files")).hasValueSatisfying(
                mailbox -> assertThat(mailbox.lastUid()).isEqualTo(2L));
    }

    @Test
    void thatAnUnknownAreaOrNoFileShouldBeRefused() throws Exception {
        mockMvc.perform(multipart("/emails/files").file(eml("a.eml", "A", "<a@x>")).param("area", "NOPE")
                        .header("Authorization", BEARER))
                .andExpect(status().isBadRequest());
        mockMvc.perform(multipart("/emails/files").param("area", "WORK").header("Authorization", BEARER))
                .andExpect(status().isBadRequest());
    }
}
