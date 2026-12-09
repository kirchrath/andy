package de.kirchrath.andy.platform.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(
        classes = SecurityTestApplication.class,
        properties = {
            "andy.mode=local",
            "andy.security.local-token=s3cret",
            "app.cors.allowed-origins=http://localhost:5173",
            "app.websocket.endpoint=/ws"
        })
@AutoConfigureMockMvc
class LocalSecurityTest {

    @Autowired
    MockMvc mvc;

    @Test
    void givenNoToken_whenCallingAnApi_thenUnauthorized() throws Exception {
        mvc.perform(get("/things").with(loopback())).andExpect(status().isUnauthorized());
    }

    @Test
    void givenTheToken_whenCallingAnApi_thenOk() throws Exception {
        mvc.perform(get("/things").with(loopback()).header("Authorization", "Bearer s3cret"))
                .andExpect(status().isOk());
    }

    @Test
    void givenNoToken_whenTheContainerDispatchesAnError_thenTheStatusOfTheErrorIsNotTurnedIntoUnauthorized() throws Exception {
        mvc.perform(get("/error").with(loopback())).andExpect(result ->
                org.assertj.core.api.Assertions.assertThat(result.getResponse().getStatus()).isNotEqualTo(401));
    }

    @Test
    void givenAWrongToken_whenCallingAnApi_thenUnauthorized() throws Exception {
        mvc.perform(get("/things").with(loopback()).header("Authorization", "Bearer nope"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void givenNoToken_whenCallingHealth_thenOk() throws Exception {
        mvc.perform(get("/actuator/health").with(loopback())).andExpect(status().isOk());
    }

    @Test
    void givenNoToken_whenCallingTheApiDocs_thenTheyAreOpenLikeOnTheServer() throws Exception {
        mvc.perform(get("/v3/api-docs").with(loopback())).andExpect(status().isOk());
    }

    @Test
    void givenTheTokenAsQueryParameter_whenCallingTheWebSocketPath_thenOk() throws Exception {
        mvc.perform(get("/ws").with(loopback()).with(request -> {
            request.setServletPath("/ws");
            return request;
        }).param("access_token", "s3cret")).andExpect(status().isOk());
    }

    @Test
    void givenTheTokenAsQueryParameter_whenCallingAnotherPath_thenUnauthorized() throws Exception {
        mvc.perform(get("/things").with(loopback()).param("access_token", "s3cret"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void givenAForeignHost_whenCallingWithTheToken_thenForbidden() throws Exception {
        mvc.perform(get("/things").header("Host", "evil.example").header("Authorization", "Bearer s3cret")
                        .with(request -> {
                            request.setServerName("evil.example");
                            return request;
                        }))
                .andExpect(status().isForbidden());
    }

    @Test
    void givenAForeignOrigin_whenCallingWithTheToken_thenForbidden() throws Exception {
        mvc.perform(get("/things").with(loopback()).header("Origin", "https://evil.example")
                        .header("Authorization", "Bearer s3cret"))
                .andExpect(status().isForbidden());
    }

    @Test
    void givenALoopbackOrigin_whenCallingWithTheToken_thenOk() throws Exception {
        mvc.perform(get("/things").with(loopback()).header("Origin", "http://localhost:5173")
                        .header("Authorization", "Bearer s3cret"))
                .andExpect(status().isOk());
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor loopback() {
        return request -> {
            request.setServerName("localhost");
            return request;
        };
    }
}
