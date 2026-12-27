package de.kirchrath.andy.admin;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "app.cors.allowed-origins=http://localhost:5174")
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class ApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void thatRequestingTheHealthShouldResultIntoUpWithoutToken() throws Exception {
        // given / when / then
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mockMvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk());
    }

    @Test
    void thatRequestingAnythingElseWithoutTokenShouldResultIntoUnauthorized() throws Exception {
        // given / when / then
        mockMvc.perform(get("/tenants")).andExpect(status().isUnauthorized());
    }

    @Test
    void thatAPreflightFromAnAllowedOriginShouldResultIntoItsOriginAllowed() throws Exception {
        // given / when / then
        mockMvc.perform(options("/tenants")
                        .header("Origin", "http://localhost:5174")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5174"));
    }
}
