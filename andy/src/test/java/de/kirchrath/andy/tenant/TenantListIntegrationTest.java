package de.kirchrath.andy.tenant;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class TenantListIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantApplicationService applicationService;

    @Autowired
    private TenantContext context;

    @Test
    void thatTheListShouldHoldTheActiveTenantsOfTheUserByNameWithTheRoleOfTheUser() throws Exception {
        // given
        var zebra = UUID.randomUUID();
        var apple = UUID.randomUUID();
        var locked = UUID.randomUUID();
        var foreign = UUID.randomUUID();
        context.runGlobal(() -> {
            applicationService.create(zebra, "Zebra-" + zebra);
            applicationService.create(apple, "apple-" + apple);
            applicationService.create(locked, "Locked");
            applicationService.create(foreign, "Foreign");
            applicationService.lock(locked);
        });

        // when
        var result = mockMvc.perform(get("/tenants").with(jwt().jwt(token -> token.claim("andy_tenants", List.of(
                Map.of("id", zebra.toString(), "role", "MEMBER"),
                Map.of("id", apple.toString(), "role", "OWNER"),
                Map.of("id", locked.toString(), "role", "OWNER"))))));

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(apple.toString()))
                .andExpect(jsonPath("$[0].name").value("apple-" + apple))
                .andExpect(jsonPath("$[0].role").value("OWNER"))
                .andExpect(jsonPath("$[1].id").value(zebra.toString()))
                .andExpect(jsonPath("$[1].role").value("MEMBER"));
    }

    @Test
    void thatARequestWithoutTokenShouldResultIntoUnauthorized() throws Exception {
        // when
        var result = mockMvc.perform(get("/tenants"));

        // then
        result.andExpect(status().isUnauthorized());
    }
}
