package de.kirchrath.andy.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class ElementTypeIntegrationTest {

    private static final String PATH = "/t/{tenantId}/settings/element-types";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private de.kirchrath.andy.platform.api.ElementTypes elementTypes;

    private UUID tenantId;
    private UUID userId;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        userId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
    }

    @Test
    void thatANewTenantShouldResultIntoAllTypesActive() throws Exception {
        // given / when / then
        mockMvc.perform(as("OWNER", get(PATH, tenantId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(6))
                .andExpect(jsonPath("$.items[0].type").value("TASK"))
                .andExpect(jsonPath("$.items[0].active").value(true))
                .andExpect(jsonPath("$.items[1].type").value("APPOINTMENT"))
                .andExpect(jsonPath("$.items[2].type").value("NOTE"))
                .andExpect(jsonPath("$.items[2].active").value(true))
                .andExpect(jsonPath("$.items[3].type").value("SHOPPING"))
                .andExpect(jsonPath("$.items[3].active").value(true))
                .andExpect(jsonPath("$.items[4].type").value("CONTRACT"))
                .andExpect(jsonPath("$.items[4].active").value(true))
                .andExpect(jsonPath("$.items[5].type").value("INVOICE"))
                .andExpect(jsonPath("$.items[5].active").value(true));
    }

    @Test
    void thatSwitchingATypeOffAndOnShouldResultIntoOneRowOnlyWhileItIsOff() throws Exception {
        // given / when
        mockMvc.perform(set("OWNER", "APPOINTMENT", false))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("APPOINTMENT"))
                .andExpect(jsonPath("$.active").value(false));
        mockMvc.perform(set("OWNER", "APPOINTMENT", false)).andExpect(status().isOk());

        // then
        assertThat(rows()).isEqualTo(1);
        mockMvc.perform(as("OWNER", get(PATH, tenantId)))
                .andExpect(jsonPath("$.items[0].active").value(true))
                .andExpect(jsonPath("$.items[1].active").value(false));

        // when
        mockMvc.perform(set("OWNER", "APPOINTMENT", true)).andExpect(jsonPath("$.active").value(true));
        mockMvc.perform(set("OWNER", "APPOINTMENT", true)).andExpect(status().isOk());

        // then
        assertThat(rows()).isZero();
    }

    @Test
    void thatOtherModulesShouldSeeWhichTypesAreOn() throws Exception {
        // given
        mockMvc.perform(set("OWNER", "APPOINTMENT", false)).andExpect(status().isOk());

        // when / then
        assertThat(context.callInTenant(tenantId, () -> elementTypes.isEnabled(de.kirchrath.andy.platform.api.ElementKind.TASK)))
                .isTrue();
        assertThat(context.callInTenant(tenantId,
                () -> elementTypes.isEnabled(de.kirchrath.andy.platform.api.ElementKind.APPOINTMENT))).isFalse();
    }

    @Test
    void thatAMemberShouldResultIntoForbidden() throws Exception {
        // given / when / then
        mockMvc.perform(as("MEMBER", get(PATH, tenantId))).andExpect(status().isForbidden());
        mockMvc.perform(set("MEMBER", "TASK", false)).andExpect(status().isForbidden());
        assertThat(rows()).isZero();
    }

    @Test
    void thatAnInvalidRequestShouldResultIntoBadRequest() throws Exception {
        // given / when / then
        mockMvc.perform(set("OWNER", "UNKNOWN", false)).andExpect(status().isBadRequest());
        mockMvc.perform(as("OWNER", put(PATH + "/TASK", tenantId).contentType(MediaType.APPLICATION_JSON).content("{}")))
                .andExpect(status().isBadRequest());
    }

    private long rows() {
        return context.callInTenant(tenantId, () -> jdbcClient.sql("SELECT count(*) FROM disabled_element_type")
                .query(Long.class).single());
    }

    private MockHttpServletRequestBuilder set(String role, String type, boolean active) {
        return as(role, put(PATH + "/{type}", tenantId, type).contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\": " + active + "}"));
    }

    private MockHttpServletRequestBuilder as(String role, MockHttpServletRequestBuilder request) {
        return request.with(jwt().jwt(token -> token.subject(userId.toString())
                .claim("andy_tenants", List.of(Map.of("id", tenantId.toString(), "role", role)))));
    }
}
