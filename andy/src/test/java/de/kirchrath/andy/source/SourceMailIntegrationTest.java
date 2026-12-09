package de.kirchrath.andy.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.notification.data.entity.Notification;
import de.kirchrath.andy.notification.data.repository.NotificationRepository;
import de.kirchrath.andy.notification.dto.NotificationChangedDto;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.NotificationKind;
import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.source.api.SourceInputEventDto;
import de.kirchrath.andy.source.data.entity.Source;
import de.kirchrath.andy.source.data.entity.SourceCursor;
import de.kirchrath.andy.source.data.entity.SourceType;
import de.kirchrath.andy.source.data.repository.SourceCursorRepository;
import de.kirchrath.andy.source.data.repository.SourceRepository;
import de.kirchrath.andy.platform.api.HostNotAllowedException;
import de.kirchrath.andy.source.outbound.ImapAccount;
import de.kirchrath.andy.platform.api.HostPolicy;
import de.kirchrath.andy.source.services.SourcePollApplicationService;
import de.kirchrath.andy.tenant.services.TenantApplicationService;
import jakarta.mail.Message;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

/** A real IMAP server (GreenMail): the first read, the next ones, the limit per poll and the test of a source. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfig.class, SourceMailIntegrationTest.GreenMailConfig.class})
@TestPropertySource(properties = "app.source.max-per-poll=2")
class SourceMailIntegrationTest {

    private static final int IMAPS_PORT = 3993;
    private static final int SMTP_PORT = 3025;

    @TestConfiguration(proxyBeanMethods = false)
    static class GreenMailConfig {

        @Bean
        GenericContainer<?> greenMailContainer() {
            return new GenericContainer<>(DockerImageName.parse("greenmail/standalone:2.1.15"))
                    .withEnv("GREENMAIL_OPTS", "-Dgreenmail.setup.test.all -Dgreenmail.hostname=0.0.0.0"
                            + " -Dgreenmail.users.login=email")
                    .withExposedPorts(IMAPS_PORT, SMTP_PORT);
        }

        @Bean
        DynamicPropertyRegistrar greenMailProperties(GenericContainer<?> greenMailContainer) {
            return registry -> {
                registry.add("app.source.session[mail.imaps.ssl.trust]", () -> "*");
                registry.add("app.source.session[mail.imaps.ssl.checkserveridentity]", () -> "false");
            };
        }
    }

    @Autowired
    private GenericContainer<?> greenMailContainer;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private TenantEncryption encryption;

    @Autowired
    private SourceRepository sourceRepository;

    @Autowired
    private SourceCursorRepository cursorRepository;

    @Autowired
    private SourcePollApplicationService pollService;

    @Autowired
    private de.kirchrath.andy.document.data.repository.DocumentRepository documentRepository;

    @Autowired
    private de.kirchrath.andy.source.outbound.ImapMailClient imapClient;

    @MockitoBean
    private EventPublisher eventPublisher;

    @MockitoBean
    private HostPolicy hostPolicy;

    @MockitoBean
    private Push push;

    @Autowired
    private NotificationRepository notificationRepository;

    private UUID tenantId;
    private String address;
    private final String owner = UUID.randomUUID().toString();

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        address = "u" + tenantId.toString().substring(0, 8) + "@andy.test";
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
        clearInvocations(eventPublisher, push);
    }

    @Test
    void thatThePollsShouldResultIntoTheMailsSinceTheStartDayAtMostTwoAtATimeAndNothingTwice() throws Exception {
        // given
        var source = source(LocalDate.now().minusDays(1), "INBOX", address);
        send("First", "One");
        send("Second", "Two");
        send("Third", "Three");

        // when
        poll();

        // then
        assertThat(events()).extracting(SourceInputEventDto::subject).containsExactly("First", "Second");
        var first = events().getFirst();
        assertThat(first.sourceId()).isEqualTo(source.id());
        assertThat(first.externalId()).matches("\\d+:1");
        assertThat(first.from()).isEqualTo("Sender <sender@andy.test>");
        assertThat(first.text()).contains("Subject: First").endsWith("\n\nOne");
        assertThat(first.id()).isNotEqualTo(events().get(1).id());
        assertThat(cursor(source).lastUid()).isEqualTo(2);

        // when
        clearInvocations(eventPublisher);
        poll();

        // then
        assertThat(events()).extracting(SourceInputEventDto::subject).containsExactly("Third");
        assertThat(cursor(source).lastUid()).isEqualTo(3);

        // when
        clearInvocations(eventPublisher);
        poll();

        // then
        verify(eventPublisher, never()).publish(any(), any(), any());
        assertThat(cursor(source).lastUid()).isEqualTo(3);
    }

    @Test
    void thatMailsMatchingAnExclusionShouldBeSkippedAndCountedButMoveTheCursor() throws Exception {
        // given
        var source = source(LocalDate.now().minusDays(1), "INBOX", address);
        context.runInTenant(tenantId, () -> sourceRepository.save(source.toBuilder()
                .excludedSenders(List.of("NOBODY@andy.test")).excludedSubjects(List.of("newsletter"))
                .excludedTexts(List.of("unsubscribe")).build()));
        send("Weekly Newsletter", "Hello");
        send("Offer", "Click to UNSUBSCRIBE");
        send("Keep", "Important");

        // when
        poll();
        clearInvocations(eventPublisher);
        poll();

        // then
        assertThat(cursor(source).skippedMails()).isEqualTo(2);
        assertThat(cursor(source).lastUid()).isEqualTo(3);
    }

    @Test
    void thatThePdfFilesOfAnEmailShouldBeKeptForItsInputAndOtherFilesNot() throws Exception {
        // given
        source(LocalDate.now().minusDays(1), "INBOX", address);
        var message = new MimeMessage(Session.getInstance(smtp()));
        message.setFrom(new InternetAddress("sender@andy.test", "Sender"));
        message.setRecipient(Message.RecipientType.TO, new InternetAddress(address));
        message.setSubject("Invoice");
        var body = new jakarta.mail.internet.MimeMultipart();
        var text = new jakarta.mail.internet.MimeBodyPart();
        text.setText("Attached");
        body.addBodyPart(text);
        var pdf = new jakarta.mail.internet.MimeBodyPart();
        pdf.setDataHandler(new jakarta.activation.DataHandler(new jakarta.mail.util.ByteArrayDataSource(new byte[] {1, 2, 3}, "application/pdf")));
        pdf.setFileName("invoice.pdf");
        body.addBodyPart(pdf);
        var image = new jakarta.mail.internet.MimeBodyPart();
        image.setDataHandler(new jakarta.activation.DataHandler(new jakarta.mail.util.ByteArrayDataSource(new byte[] {9}, "image/png")));
        image.setFileName("logo.png");
        body.addBodyPart(image);
        message.setContent(body);
        Transport.send(message);

        // when
        poll();

        // then
        var inputId = events().getFirst().id();
        var files = context.callInTenant(tenantId, () -> documentRepository.findAll());
        assertThat(files).extracting("fileName", "ownerId", "size").containsExactly(
                org.assertj.core.api.Assertions.tuple("invoice.pdf", inputId, 3L));
    }

    @Test
    void thatAStartDayInTheFutureShouldResultIntoNoMailsAndAPositionAfterTheOldOnes() throws Exception {
        // given
        var source = source(LocalDate.now().plusDays(1), "INBOX", address);
        send("Old", "Before");

        // when
        poll();
        send("New", "After");
        poll();

        // then
        assertThat(events()).extracting(SourceInputEventDto::subject).containsExactly("New");
        assertThat(cursor(source).lastUid()).isEqualTo(2);
    }

    @Test
    void thatAChangedUidValidityShouldResultIntoReadingSinceTheStartDayAgain() throws Exception {
        // given
        var source = source(LocalDate.now().minusDays(1), "INBOX", address);
        send("Only", "Mail");
        poll();
        var firstId = events().getFirst().id();
        clearInvocations(eventPublisher);
        var cursor = cursor(source);
        context.runInTenant(tenantId,
                () -> cursorRepository.save(cursor.toBuilder().uidValidity(cursor.uidValidity() + 1).build()));

        // when
        poll();

        // then
        assertThat(events()).extracting(SourceInputEventDto::subject).containsExactly("Only");
        assertThat(events().getFirst().id()).isEqualTo(firstId);
        assertThat(cursor(source).uidValidity()).isEqualTo(cursor.uidValidity());
    }

    @Test
    void thatASourceWithAWrongPasswordShouldNotHoldUpTheOthersOrMoveItsCursor() throws Exception {
        // given
        var broken = source(LocalDate.now().minusDays(1), "INBOX", "wrong");
        send("Mail", "Text");
        var good = source(LocalDate.now().minusDays(1), "INBOX", address);

        // when
        poll();

        // then
        assertThat(events()).extracting(SourceInputEventDto::sourceId).containsOnly(good.id());
        assertThat(cursor(broken)).extracting(SourceCursor::uidValidity, SourceCursor::lastUid, SourceCursor::failures)
                .containsExactly(null, null, 1);
        assertThat(notifications()).extracting(Notification::recipient, Notification::kind, Notification::subjectId,
                Notification::text).containsExactly(org.assertj.core.groups.Tuple.tuple(owner,
                        NotificationKind.SOURCE_RECONNECT, broken.id(), "Mails"));
        verify(push).toTenant("notifications", new NotificationChangedDto());

        // when
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .delete("/t/{tenantId}/sources/{id}", tenantId, broken.id()).with(member()))
                .andExpect(status().isNoContent());

        // then
        assertThat(notifications()).isEmpty();
    }

    @Test
    void thatOtherFailuresShouldNotifyAfterFiveInARowAndTheNextSuccessfulReadShouldTakeTheNotificationBack()
            throws Exception {
        // given
        send("Mail", "Text");
        var source = source(LocalDate.now().minusDays(1), "Missing", address);

        // when / then
        for (var read = 1; read <= 4; read++) {
            pollDue();
            assertThat(cursor(source).failures()).isEqualTo(read);
            assertThat(notifications()).isEmpty();
        }
        poll();
        assertThat(cursor(source).failures()).isEqualTo(4);
        pollDue();
        assertThat(notifications()).hasSize(1);
        pollDue();
        assertThat(notifications()).hasSize(1);
        verify(push, times(1)).toTenant("notifications", new NotificationChangedDto());

        // when
        context.runInTenant(tenantId, () -> sourceRepository.save(source.toBuilder().mailbox("INBOX").build()));
        pollDue();

        // then
        assertThat(cursor(source).failures()).isZero();
        assertThat(notifications()).isEmpty();
        verify(push, times(2)).toTenant("notifications", new NotificationChangedDto());
        assertThat(events()).hasSize(1);
    }

    @Test
    void thatAnOAuthSignInShouldFailAgainstAServerThatHasNoAccessTokens() {
        // given
        var account = new ImapAccount("Mails", greenMailContainer.getHost(), greenMailContainer.getMappedPort(IMAPS_PORT),
                address, "token", "INBOX", true);

        // when / then
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> imapClient.check(account))
                .isInstanceOf(de.kirchrath.andy.source.exception.SourceFetchException.class);
    }

    @Test
    void thatAFailedReadShouldMakeTheSourceWaitLongerEachTime() throws Exception {
        // given
        var source = source(LocalDate.now().minusDays(1), "Missing", address);

        // when
        poll();

        // then
        assertThat(cursor(source).nextAttempt()).isBetween(OffsetDateTime.now().plusSeconds(100),
                OffsetDateTime.now().plusSeconds(140));

        // when
        pollDue();

        // then
        assertThat(cursor(source).failures()).isEqualTo(2);
        assertThat(cursor(source).nextAttempt()).isBetween(OffsetDateTime.now().plusSeconds(220),
                OffsetDateTime.now().plusSeconds(260));

        // when many reads failed
        context.runInTenant(tenantId, () -> cursorRepository.save(cursor(source).toBuilder().failures(30).nextAttempt(null).build()));
        poll();

        // then the wait is capped
        assertThat(cursor(source).nextAttempt()).isBetween(OffsetDateTime.now().plusMinutes(59),
                OffsetDateTime.now().plusMinutes(61));

        // when the wait is over
        context.runInTenant(tenantId, () -> cursorRepository.save(
                cursor(source).toBuilder().nextAttempt(OffsetDateTime.now().minusMinutes(1)).build()));
        poll();

        // then
        assertThat(cursor(source).failures()).isEqualTo(32);
    }

    @Test
    void thatASourceThatCannotBeProcessedShouldNotHoldUpTheOthers() throws Exception {
        // given
        send("Mail", "Text");
        var garbled = source(LocalDate.now().minusDays(1), "INBOX", address);
        context.runInTenant(tenantId, () -> sourceRepository.save(garbled.toBuilder().password("garbage").build()));
        var good = source(LocalDate.now().minusDays(1), "INBOX", address);

        // when
        poll();

        // then
        assertThat(events()).extracting(SourceInputEventDto::sourceId).containsOnly(good.id());
    }

    @Test
    void thatTestingASourceShouldResultIntoSuccessOrTheReasonOfTheFailure() throws Exception {
        // given
        send("Creates", "the mailbox");
        var working = source(LocalDate.now(), "INBOX", address);
        var wrongPassword = source(LocalDate.now(), "INBOX", "wrong");
        var noMailbox = source(LocalDate.now(), "Missing", address);
        var forbidden = source(LocalDate.now(), "INBOX", address);

        // when / then
        test(working).andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").doesNotExist());
        test(wrongPassword).andExpect(jsonPath("$.success").value(false)).andExpect(jsonPath("$.message").isNotEmpty());
        test(noMailbox).andExpect(jsonPath("$.success").value(false));
        doThrow(new HostNotAllowedException("not public")).when(hostPolicy).check(any());
        test(forbidden).andExpect(jsonPath("$.success").value(false)).andExpect(jsonPath("$.message").value("not public"));
        mockMvc.perform(post("/t/{tenantId}/sources/{id}/test", tenantId, UUID.randomUUID()).with(member()))
                .andExpect(status().isNotFound());
    }

    private org.springframework.test.web.servlet.ResultActions test(Source source) throws Exception {
        return mockMvc.perform(post("/t/{tenantId}/sources/{id}/test", tenantId, source.id()).with(member()));
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor member() {
        return jwt().jwt(token -> token.subject(owner)
                .claim("andy_tenants", List.of(Map.of("id", tenantId.toString(), "role", "MEMBER"))));
    }

    private Source source(LocalDate since, String mailbox, String password) {
        return context.callInTenant(tenantId, () -> sourceRepository.save(Source.builder()
                .owner(owner)
                .type(SourceType.MAIL_IMAP)
                .name("Mails")
                .host(greenMailContainer.getHost())
                .port(greenMailContainer.getMappedPort(IMAPS_PORT))
                .username(address)
                .password(encryption.encrypt(password))
                .mailbox(mailbox)
                .since(since)
                .build()));
    }

    /** Reads the sources even if they wait after a failure. */
    private void pollDue() {
        context.runInTenant(tenantId, () -> cursorRepository.findAll()
                .forEach(cursor -> cursorRepository.save(cursor.toBuilder().nextAttempt(null).build())));
        poll();
    }

    private void poll() {
        context.runInTenant(tenantId, pollService::poll);
    }

    private List<Notification> notifications() {
        return context.callInTenant(tenantId, () -> notificationRepository.findAll());
    }

    private SourceCursor cursor(Source source) {
        return context.callInTenant(tenantId, () -> cursorRepository.findBySourceId(source.id())).orElseThrow();
    }

    private List<SourceInputEventDto> events() {
        var captor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, org.mockito.Mockito.atLeast(0)).publish(eq("andy_source_input"), any(), captor.capture());
        return captor.getAllValues().stream().map(SourceInputEventDto.class::cast).toList();
    }

    private Properties smtp() {
        var properties = new Properties();
        properties.put("mail.smtp.host", greenMailContainer.getHost());
        properties.put("mail.smtp.port", String.valueOf(greenMailContainer.getMappedPort(SMTP_PORT)));
        return properties;
    }

    private void send(String subject, String text) throws Exception {
        var message = new MimeMessage(Session.getInstance(smtp()));
        message.setFrom(new InternetAddress("sender@andy.test", "Sender"));
        message.setRecipient(Message.RecipientType.TO, new InternetAddress(address));
        message.setSubject(subject);
        message.setText(text);
        Transport.send(message);
    }
}
