package de.kirchrath.andy.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.api.TenantStatusDto;
import de.kirchrath.andy.tenant.api.TenantStatusEventDto;
import de.kirchrath.andy.tenant.data.entity.Tenant;
import de.kirchrath.andy.tenant.data.entity.TenantState;
import de.kirchrath.andy.tenant.data.repository.TenantRepository;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
@TestPropertySource(properties = "app.tenant.migration-location=classpath:db/migration/tenant-test")
class TenantDeletionRequestIntegrationTest {

    private static final String TOPIC = "andy_tenant_status";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantApplicationService applicationService;

    @Autowired
    private TenantRepository repository;

    @Autowired
    private TenantContext context;

    @MockitoBean
    private EventPublisher eventPublisher;

    private UUID tenantId;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> applicationService.create(tenantId, "Family"));
        clearInvocations(eventPublisher);
    }

    @Test
    void thatAnOwnerRequestingTheDeletionShouldResultIntoAcceptedAndTheRequestForAndyAdminWhileTheTenantStaysActive()
            throws Exception {
        // given / when
        mockMvc.perform(as("OWNER", tenantId, post("/t/{tenantId}/deletion-request", tenantId)))
                .andExpect(status().isAccepted())
                .andExpect(content().string(""));

        // then
        verify(eventPublisher).publish(TOPIC, tenantId,
                new TenantStatusEventDto(tenantId, TenantStatusDto.DELETION_REQUESTED));
        assertThat(context.callGlobal(() -> repository.findById(tenantId))).get()
                .extracting(Tenant::status).isEqualTo(TenantState.ACTIVE);
    }

    @Test
    void thatAMemberRequestingTheDeletionShouldResultIntoForbiddenAndNoRequest() throws Exception {
        // given / when / then
        mockMvc.perform(as("MEMBER", tenantId, post("/t/{tenantId}/deletion-request", tenantId)))
                .andExpect(status().isForbidden());
        verify(eventPublisher, never()).publish(any(), any(), any());
    }

    @Test
    void thatANonMemberRequestingTheDeletionShouldResultIntoNotFoundAndNoRequest() throws Exception {
        // given / when / then
        mockMvc.perform(as("OWNER", UUID.randomUUID(), post("/t/{tenantId}/deletion-request", tenantId)))
                .andExpect(status().isNotFound());
        verify(eventPublisher, never()).publish(any(), any(), any());
    }

    @Test
    void thatALockedTenantShouldResultIntoNotFoundAndNoRequest() throws Exception {
        // given
        context.runGlobal(() -> applicationService.lock(tenantId));

        // when / then
        mockMvc.perform(as("OWNER", tenantId, post("/t/{tenantId}/deletion-request", tenantId)))
                .andExpect(status().isNotFound());
        verify(eventPublisher, never()).publish(any(), any(), any());
    }

    private MockHttpServletRequestBuilder as(String role, UUID memberOf, MockHttpServletRequestBuilder request) {
        return request.with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString())
                .claim("andy_tenants", List.of(Map.of("id", memberOf.toString(), "role", role)))));
    }
}
