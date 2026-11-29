package de.kirchrath.andy.mail.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import de.kirchrath.andy.mail.config.TestcontainersConfig;
import de.kirchrath.andy.mail.data.entity.LifeArea;
import de.kirchrath.andy.mail.data.entity.MailboxStatus;
import de.kirchrath.andy.mail.data.repository.EmailRepository;
import de.kirchrath.andy.mail.data.repository.MailboxRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = "app.mail.poll-interval=1h")
@Import(TestcontainersConfig.class)
class MailDirectoryIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final String EMAIL_TOPIC = "andy_mail_email";
    private static final Path DIRECTORY = createDirectory();

    @Autowired
    private MailApplicationService mailApplicationService;

    @Autowired
    private MailboxRepository mailboxRepository;

    @Autowired
    private EmailRepository emailRepository;

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private JsonMapper jsonMapper;

    private Consumer<String, String> consumer;

    @DynamicPropertySource
    static void directory(DynamicPropertyRegistry registry) {
        registry.add("app.mail.directories.outlook.path", DIRECTORY::toString);
        registry.add("app.mail.directories.outlook.area", () -> "WORK");
        registry.add("app.mail.directories.outlook.stable-after", () -> "0s");
        registry.add("app.mail.directories.missing.path", () -> DIRECTORY.resolve("missing").toString());
        registry.add("app.mail.directories.missing.area", () -> "PERSONAL");
        registry.add("app.mail.directories.missing.stable-after", () -> "0s");
    }

    @BeforeEach
    void setUp() throws IOException {
        emailRepository.deleteAll();
        mailboxRepository.deleteAll();
        try (Stream<Path> files = Files.list(DIRECTORY)) {
            for (var file : files.toList()) {
                Files.delete(file);
            }
        }
        var bootstrapServers = String.join(",", kafkaConnectionDetails.getBootstrapServers());
        var consumerProps = KafkaTestUtils.consumerProps(bootstrapServers, "test-" + UUID.randomUUID());
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");
        consumer = new DefaultKafkaConsumerFactory<>(consumerProps, new StringDeserializer(), new StringDeserializer())
                .createConsumer();
        consumer.subscribe(List.of(EMAIL_TOPIC));
        await().atMost(TIMEOUT).until(() -> {
            consumer.poll(Duration.ofMillis(100));
            return !consumer.assignment().isEmpty();
        });
    }

    @AfterEach
    void tearDown() {
        consumer.close();
    }

    @Test
    void thatListingTheDirectoriesShouldResultIntoAllConfiguredDirectoriesByName() {
        // when
        var names = mailApplicationService.findDirectoryNames();

        // then
        assertThat(names).containsExactly("missing", "outlook");
    }

    @Test
    void thatAFileShouldResultIntoASavedPublishedAndDeletedEmail() throws Exception {
        // given
        var file = write("a.txt", """
                Message-Id: <abc@outlook.test>
                From: Jürgen <j@andy.test>
                To: andy@andy.test
                Subject: Invoice 4711
                Date: 2026-11-28T09:30:00+01:00
                Attachment: invoice.pdf

                Please pay the invoice by Friday.
                """);

        // when
        mailApplicationService.pollDirectory("outlook");

        // then
        var event = awaitRecords(1).getFirst();
        var mailbox = mailboxRepository.findByAccount("outlook").orElseThrow();
        var email = emailRepository.findByMailboxId(mailbox.id()).getFirst();
        assertThat(email.area()).isEqualTo(LifeArea.WORK);
        assertThat(email.subject()).isEqualTo("Invoice 4711");
        assertThat(email.uid()).isEqualTo(1);
        assertThat(mailbox.lastUid()).isEqualTo(1);
        assertThat(mailbox.status()).isEqualTo(MailboxStatus.OK);
        assertThat(mailbox.address()).isEqualTo(DIRECTORY.toString());
        assertThat(event.get("id").asString()).isEqualTo(email.id().toString());
        assertThat(event.get("data").get("account").asString()).isEqualTo("outlook");
        assertThat(event.get("data").get("area").asString()).isEqualTo("WORK");
        assertThat(event.get("data").get("from").asString()).isEqualTo("Jürgen <j@andy.test>");
        assertThat(event.get("data").get("text").asString()).isEqualTo("Please pay the invoice by Friday.");
        assertThat(event.get("data").get("attachments").get(0).get("name").asString()).isEqualTo("invoice.pdf");
        assertThat(file).doesNotExist();
    }

    @Test
    void thatTheSameEmailTwiceShouldResultIntoOneEmailAndBothFilesDeleted() throws Exception {
        // given
        var first = write("a.txt", "Message-Id: <same@outlook.test>\n\nFirst");
        mailApplicationService.pollDirectory("outlook");
        var second = write("b.txt", "Message-Id: <same@outlook.test>\n\nSecond");

        // when
        mailApplicationService.pollDirectory("outlook");

        // then
        var mailbox = mailboxRepository.findByAccount("outlook").orElseThrow();
        assertThat(emailRepository.findByMailboxId(mailbox.id())).hasSize(1);
        assertThat(awaitRecords(1)).hasSize(1);
        assertThat(first).doesNotExist();
        assertThat(second).doesNotExist();
    }

    @Test
    void thatFilesWithoutMessageIdShouldResultIntoOneEmailPerContent() throws Exception {
        // given
        write("a.txt", "Subject: One\n\nText");
        write("b.txt", "Subject: One\n\nText");
        write("c.txt", "Subject: Two\n\nText");

        // when
        mailApplicationService.pollDirectory("outlook");

        // then
        var mailbox = mailboxRepository.findByAccount("outlook").orElseThrow();
        assertThat(emailRepository.findByMailboxId(mailbox.id())).hasSize(2);
        assertThat(mailbox.lastUid()).isEqualTo(2);
    }

    @Test
    void thatABrokenFileShouldStayAndNotStopTheOtherFiles() throws Exception {
        // given
        var broken = write("a.txt", "Date: yesterday\n\nBroken");
        var good = write("b.txt", "Subject: Good\n\nText");

        // when
        mailApplicationService.pollDirectory("outlook");

        // then
        var mailbox = mailboxRepository.findByAccount("outlook").orElseThrow();
        assertThat(emailRepository.findByMailboxId(mailbox.id())).singleElement()
                .satisfies(email -> assertThat(email.subject()).isEqualTo("Good"));
        assertThat(mailbox.status()).isEqualTo(MailboxStatus.OK);
        assertThat(broken).exists();
        assertThat(good).doesNotExist();
    }

    @Test
    void thatAMissingDirectoryShouldResultIntoAFailedMailboxWithItsError() {
        // when
        mailApplicationService.pollDirectory("missing");
        mailApplicationService.pollDirectory("missing");

        // then
        var mailbox = mailboxRepository.findByAccount("missing").orElseThrow();
        assertThat(mailbox.status()).isEqualTo(MailboxStatus.FAILED);
        assertThat(mailbox.failures()).isEqualTo(2);
        assertThat(mailbox.lastError()).isNotBlank();
    }

    @Test
    void thatPollingAnEmptyDirectoryShouldResultIntoNoEmail() {
        // when
        mailApplicationService.pollDirectory("outlook");

        // then
        var mailbox = mailboxRepository.findByAccount("outlook").orElseThrow();
        assertThat(emailRepository.findByMailboxId(mailbox.id())).isEmpty();
        assertThat(mailbox.lastPolledDate()).isNotNull();
    }

    private Path write(String name, String content) throws IOException {
        var path = Files.writeString(DIRECTORY.resolve(name), content);
        Files.setLastModifiedTime(path, FileTime.from(Instant.now().minusSeconds(60)));
        return path;
    }

    private List<JsonNode> awaitRecords(int count) {
        var values = new ArrayList<String>();
        await().atMost(TIMEOUT).until(() -> {
            KafkaTestUtils.getRecords(consumer, Duration.ofMillis(200)).records(EMAIL_TOPIC)
                    .forEach(record -> values.add(record.value()));
            return values.size() >= count;
        });
        return values.stream().map(jsonMapper::readTree).toList();
    }

    private static Path createDirectory() {
        try {
            return Files.createTempDirectory("andy-mail-directory");
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
