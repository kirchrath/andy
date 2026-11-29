package de.kirchrath.andy.kafka.inbound;

import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import de.kirchrath.andy.kafka.config.TestcontainersConfig;
import de.kirchrath.andy.kafka.data.repository.ClusterRepository;

@SpringBootTest(properties = {
    "app.sources.poll-interval=1h",
    "app.sources.clusters.partner.bootstrap-servers=localhost:1",
    "app.sources.clusters.partner.area=WORK",
    "app.sources.clusters.home.bootstrap-servers=localhost:2",
    "app.sources.clusters.home.area=PERSONAL",
    "app.sources.clusters.home.topic-pattern=errors-.*",
    "app.cors.allowed-origins=https://andy.internal"
})
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class ClusterControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ClusterRepository clusterRepository;

    @BeforeEach
    void setUp() {
        clusterRepository.deleteAll();
    }

    @Test
    void thatListingClustersShouldResultIntoTheConfiguredClustersWithoutCredentials() throws Exception {
        // when / then
        mockMvc.perform(get("/clusters").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].name").value(contains("home", "partner")))
                .andExpect(jsonPath("$.items[0].area").value("PERSONAL"))
                .andExpect(jsonPath("$.items[0].bootstrapServers").value("localhost:2"))
                .andExpect(jsonPath("$.items[0].topicPattern").value("errors-.*"))
                .andExpect(jsonPath("$.items[0].enabled").value(true))
                .andExpect(jsonPath("$.items[0].status").value("OK"))
                .andExpect(jsonPath("$.items[0].failures").value(0))
                .andExpect(jsonPath("$.items[0].properties").doesNotExist())
                .andExpect(jsonPath("$.items[1].topicPattern").value(".*dlt$"));
    }

    @Test
    void thatDisablingAndEnablingAClusterShouldResultIntoItsNewState() throws Exception {
        // when / then
        mockMvc.perform(put("/clusters/partner/enabled").with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("partner"))
                .andExpect(jsonPath("$.enabled").value(false));
        mockMvc.perform(get("/clusters").with(jwt()))
                .andExpect(jsonPath("$.items[1].enabled").value(false))
                .andExpect(jsonPath("$.items[0].enabled").value(true));
        mockMvc.perform(put("/clusters/partner/enabled").with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":true}"))
                .andExpect(jsonPath("$.enabled").value(true));
    }

    @Test
    void thatChangingAnUnknownClusterShouldResultIntoNotFound() throws Exception {
        // when / then
        mockMvc.perform(put("/clusters/unknown/enabled").with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":true}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void thatChangingAClusterWithoutABodyShouldResultIntoABadRequest() throws Exception {
        // when / then
        mockMvc.perform(put("/clusters/partner/enabled").with(jwt()).contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }

    @Test
    void thatRequestsWithoutTokenShouldResultIntoUnauthorized() throws Exception {
        // when / then
        mockMvc.perform(get("/clusters")).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/clusters/partner/enabled")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":true}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void thatARequestFromTheFrontendOriginShouldResultIntoCorsHeaders() throws Exception {
        // when / then
        mockMvc.perform(get("/clusters").with(jwt()).header(HttpHeaders.ORIGIN, "https://andy.internal"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://andy.internal"));
    }
}
