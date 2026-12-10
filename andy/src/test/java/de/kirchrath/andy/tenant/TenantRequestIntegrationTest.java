package de.kirchrath.andy.tenant;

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
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfig.class, TenantRequestIntegrationTest.SchemaController.class})
class TenantRequestIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantApplicationService applicationService;

    @Autowired
    private TenantContext context;

    @MockitoBean
    private EventPublisher eventPublisher;

    private UUID active;
    private UUID locked;

    @BeforeEach
    void createTenants() {
        active = UUID.randomUUID();
        locked = UUID.randomUUID();
        context.runGlobal(() -> {
            applicationService.create(active, "Family");
            applicationService.create(locked, "Club");
            applicationService.lock(locked);
        });
    }

    @Test
    void thatAMemberRequestingAnActiveTenantShouldResultIntoTheSchemaOfTheTenant() throws Exception {
        // given / when / then
        mockMvc.perform(member(get("/t/{tenantId}/schema", active), active, "MEMBER"))
                .andExpect(status().isOk())
                .andExpect(content().string(context.schemaOf(active)));
    }

    @Test
    void thatRequestsWithoutAUsableTenantShouldResultIntoNotFound() throws Exception {
        // given
        var unknown = UUID.randomUUID();

        // when / then
        mockMvc.perform(member(get("/schema"), active, "OWNER")).andExpect(status().isNotFound());
        mockMvc.perform(member(get("/t/{tenantId}/schema", active), UUID.randomUUID(), "OWNER"))
                .andExpect(status().isNotFound());
        mockMvc.perform(member(get("/t/{tenantId}/schema", active), active, "owner")).andExpect(status().isNotFound());
        mockMvc.perform(member(get("/t/{tenantId}/schema", locked), locked, "OWNER")).andExpect(status().isNotFound());
        mockMvc.perform(member(get("/t/{tenantId}/schema", unknown), unknown, "OWNER")).andExpect(status().isNotFound());
    }

    @Test
    void thatRequestsWithoutTokenShouldResultIntoUnauthorizedExceptForTheOpenPaths() throws Exception {
        // given / when / then
        mockMvc.perform(get("/t/{tenantId}/schema", active)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    private static MockHttpServletRequestBuilder member(MockHttpServletRequestBuilder request, UUID tenantId, String role) {
        return request.with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString()).claim("andy_tenants",
                List.of(Map.of("id", tenantId.toString(), "role", role)))));
    }

    @TestComponent
    @RestController
    static class SchemaController {

        private final JdbcClient jdbcClient;

        SchemaController(JdbcClient jdbcClient) {
            this.jdbcClient = jdbcClient;
        }

        @GetMapping({"/t/{tenantId}/schema", "/schema"})
        String schema(@PathVariable(required = false) UUID tenantId) {
            return jdbcClient.sql("SELECT current_schema()").query(String.class).single();
        }
    }
}
