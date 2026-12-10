package de.kirchrath.andy.webpush;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.platform.api.HostNotAllowedException;
import de.kirchrath.andy.platform.api.HostPolicy;
import de.kirchrath.andy.platform.api.NotificationKind;
import de.kirchrath.andy.platform.api.Notifications;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;
import de.kirchrath.andy.webpush.data.repository.WebPushSubscriptionRepository;
import de.kirchrath.andy.webpush.outbound.WebPushSender;
import de.kirchrath.andy.webpush.outbound.WebPushSender.Result;

/** Browsers subscribe; a new notification is pushed to the browsers of its recipient only. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class WebPushIntegrationTest {

    private static final String PATH = "/t/{tenantId}/web-push";
    private static final String ENDPOINT = "https://push.example.org/send/1";
    private static final String BODY = "{\"endpoint\":\"" + ENDPOINT + "\",\"p256dh\":\"key\",\"auth\":\"auth\"}";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private Notifications notifications;

    @Autowired
    private WebPushSubscriptionRepository subscriptions;

    @MockitoBean
    private HostPolicy hostPolicy;

    @MockitoBean
    private WebPushSender sender;

    private UUID tenantId;
    private final String member = UUID.randomUUID().toString();
    private final String other = UUID.randomUUID().toString();

    @BeforeEach
    void prepare() {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
        when(hostPolicy.allowsScheme("https")).thenReturn(true);
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, String user) {
        return request.with(jwt().jwt(token -> token.subject(user)
                .claim("andy_tenants", List.of(Map.of("id", tenantId.toString(), "role", "MEMBER")))));
    }

    private void subscribe(String user, String body) throws Exception {
        mockMvc.perform(as(put(PATH + "/subscription", tenantId), user).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isNoContent());
    }

    private long count() {
        return context.callInTenant(tenantId, () -> subscriptions.count());
    }

    @Test
    void thatTheKeyShouldBeMadeOnceAndStayTheSame() throws Exception {
        // when
        var first = mockMvc.perform(as(get(PATH + "/key", tenantId), member)).andExpect(status().isOk())
                .andExpect(content().string(not(containsString(":null")))).andExpect(jsonPath("$.publicKey").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        // then
        mockMvc.perform(as(get(PATH + "/key", tenantId), other)).andExpect(content().json(first));
    }

    @Test
    void thatASubscriptionShouldBeKeptOnceAndTakenOverByTheMemberWhoSubscribesAgain() throws Exception {
        // when
        subscribe(member, BODY);
        subscribe(other, BODY);

        // then
        assertThat(count()).isEqualTo(1);
        assertThat(context.callInTenant(tenantId, () -> subscriptions.findByOwner(other))).hasSize(1);
        assertThat(context.callInTenant(tenantId, () -> subscriptions.findByOwner(member))).isEmpty();
    }

    @Test
    void thatOnlyTheOwnerShouldBeAbleToUnsubscribe() throws Exception {
        // given
        subscribe(member, BODY);

        // when / then
        mockMvc.perform(as(delete(PATH + "/subscription", tenantId).param("endpoint", ENDPOINT), other)).andExpect(status().isNoContent());
        assertThat(count()).isEqualTo(1);
        mockMvc.perform(as(delete(PATH + "/subscription", tenantId).param("endpoint", ENDPOINT), member)).andExpect(status().isNoContent());
        assertThat(count()).isZero();
    }

    @Test
    void thatAddressesThatMayNotBeUsedShouldBeRefused() throws Exception {
        // given
        when(hostPolicy.allowsScheme("http")).thenReturn(false);
        doThrow(new HostNotAllowedException("not public")).when(hostPolicy).check("internal.example.org");
        var refused = List.of("http://push.example.org/x", "https://internal.example.org/x", "https://user:pw@push.example.org/x",
                "https:///x", "https://push example.org/x");

        // when / then
        for (var endpoint : refused) {
            mockMvc.perform(as(put(PATH + "/subscription", tenantId), member).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"endpoint\":\"" + endpoint + "\",\"p256dh\":\"key\",\"auth\":\"auth\"}")).andExpect(status().isBadRequest());
        }
        mockMvc.perform(as(put(PATH + "/subscription", tenantId), member).contentType(MediaType.APPLICATION_JSON)
                .content("{\"endpoint\":\" \",\"p256dh\":\"key\",\"auth\":\"auth\"}")).andExpect(status().isBadRequest());
        assertThat(count()).isZero();
    }

    @Test
    void thatANewNotificationShouldBePushedToTheBrowsersOfItsRecipientOnly() throws Exception {
        // given
        subscribe(member, BODY);
        mockMvc.perform(as(get(PATH + "/key", tenantId), member)).andExpect(status().isOk());
        when(sender.send(any(), any(), any(), any())).thenReturn(Result.SENT);

        // when
        context.runInTenant(tenantId, () -> notifications.raise(other, NotificationKind.SOURCE_RECONNECT, UUID.randomUUID(), "Mail"));
        context.runInTenant(tenantId, () -> notifications.raise(member, NotificationKind.SOURCE_RECONNECT, UUID.randomUUID(), "Private mail"));

        // then
        var payload = ArgumentCaptor.forClass(String.class);
        verify(sender, timeout(10_000)).send(any(), any(), eq(new de.kirchrath.andy.webpush.dto.WebPushSubscriptionDto(ENDPOINT, "key", "auth")),
                payload.capture());
        assertThat(payload.getValue()).isEqualTo("{\"kind\":\"SOURCE_RECONNECT\",\"text\":\"Private mail\"}");
        assertThat(count()).isEqualTo(1);
    }

    @Test
    void thatASubscriptionThatIsGoneShouldBeRemovedAndAFailureShouldKeepIt() throws Exception {
        // given
        subscribe(member, BODY);
        mockMvc.perform(as(get(PATH + "/key", tenantId), member)).andExpect(status().isOk());
        when(sender.send(any(), any(), any(), any())).thenReturn(Result.FAILED).thenThrow(new IllegalStateException("boom")).thenReturn(Result.GONE);

        // when
        context.runInTenant(tenantId, () -> notifications.raise(member, NotificationKind.TARGET_RECONNECT, UUID.randomUUID(), "One"));
        context.runInTenant(tenantId, () -> notifications.raise(member, NotificationKind.TARGET_RECONNECT, UUID.randomUUID(), "Two"));
        context.runInTenant(tenantId, () -> notifications.raise(member, NotificationKind.TARGET_RECONNECT, UUID.randomUUID(), "Three"));

        // then
        await().atMost(Duration.ofSeconds(15)).until(() -> count() == 0);
    }

    @Test
    void thatANotificationWithoutBrowsersShouldSendNothing() {
        // when
        context.runInTenant(tenantId, () -> notifications.raise(member, NotificationKind.SOURCE_RECONNECT, UUID.randomUUID(), "Mail"));

        // then
        verify(sender, never()).send(any(), any(), any(), any());
    }
}
