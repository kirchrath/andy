package de.kirchrath.andy.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.notification.data.repository.NotificationRepository;
import de.kirchrath.andy.notification.dto.NotificationChangedDto;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.NotificationKind;
import de.kirchrath.andy.platform.api.Notifications;
import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class NotificationIntegrationTest {

    private static final String PATH = "/t/{tenantId}/notifications";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private Notifications notifications;

    @Autowired
    private NotificationRepository repository;

    @MockitoBean
    private EventPublisher eventPublisher;

    @MockitoBean
    private Push push;

    private UUID tenantId;
    private final String user = UUID.randomUUID().toString();
    private final String other = UUID.randomUUID().toString();

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
        clearInvocations(push);
    }

    @Test
    void thatRaisingTwiceShouldResultIntoOneNotificationAndOneSignalThatTheRecipientAloneSees() throws Exception {
        // given
        var source = UUID.randomUUID();

        // when
        context.runInTenant(tenantId, () -> {
            notifications.raise(user, NotificationKind.SOURCE_RECONNECT, source, "Private mail");
            notifications.raise(user, NotificationKind.SOURCE_RECONNECT, source, "Private mail");
        });

        // then
        verify(push, times(1)).toTenant("notifications", new NotificationChangedDto());
        mockMvc.perform(get(PATH, tenantId).with(member(user)))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].kind").value("SOURCE_RECONNECT"))
                .andExpect(jsonPath("$.items[0].subjectId").value(source.toString()))
                .andExpect(jsonPath("$.items[0].text").value("Private mail"));
        mockMvc.perform(get(PATH, tenantId).with(member(other)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void thatResolvingShouldRemoveTheNotificationOfEveryRecipientAndIgnoreUnknownSubjects() throws Exception {
        // given
        var subject = UUID.randomUUID();
        context.runInTenant(tenantId, () -> {
            notifications.raise(user, NotificationKind.SOURCE_RECONNECT, subject, "A");
            notifications.raise(other, NotificationKind.SOURCE_RECONNECT, subject, "A");
        });
        clearInvocations(push);

        // when
        context.runInTenant(tenantId, () -> notifications.resolve(NotificationKind.SOURCE_RECONNECT, subject));
        context.runInTenant(tenantId, () -> notifications.resolve(NotificationKind.SOURCE_RECONNECT, UUID.randomUUID()));

        // then
        assertThat(context.callInTenant(tenantId, () -> repository.count())).isZero();
        verify(push, times(1)).toTenant("notifications", new NotificationChangedDto());
        mockMvc.perform(get(PATH, tenantId).with(member(user))).andExpect(jsonPath("$.items.length()").value(0));
    }

    private RequestPostProcessor member(String sub) {
        return jwt().jwt(token -> token.subject(sub)
                .claim("andy_tenants", List.of(Map.of("id", tenantId.toString(), "role", "MEMBER"))));
    }
}
