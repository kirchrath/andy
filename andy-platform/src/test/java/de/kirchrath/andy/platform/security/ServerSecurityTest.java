package de.kirchrath.andy.platform.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(
        classes = SecurityTestApplication.class,
        properties = {"andy.mode=server", "app.cors.allowed-origins=https://andy.example", "app.websocket.endpoint=/ws"})
@AutoConfigureMockMvc
class ServerSecurityTest {

    @Autowired
    MockMvc mvc;

    @Test
    void givenNoToken_whenCallingAnApi_thenUnauthorized() throws Exception {
        mvc.perform(get("/things")).andExpect(status().isUnauthorized());
    }

    @Test
    void givenAJwt_whenCallingAnApi_thenOk() throws Exception {
        mvc.perform(get("/things").with(jwt())).andExpect(status().isOk());
    }

    @Test
    void givenNoToken_whenCallingHealth_thenOk() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void givenAllowedOrigin_whenPreflight_thenCorsHeadersAreSet() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options("/things")
                        .header("Origin", "https://andy.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://andy.example"));
    }

    @Test
    void givenTokenAsQueryParameter_whenCallingTheWebSocketPath_thenTheResolverReadsIt() throws Exception {
        // the decoder rejects every token, so "invalid_token" shows that the token was read
        mvc.perform(get("/ws").with(request -> {
                    request.setServletPath("/ws");
                    return request;
                }).param("access_token", "abc"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", org.hamcrest.Matchers.containsString("invalid_token")));
    }

    @Test
    void givenTokenAsQueryParameter_whenCallingAnotherPath_thenTheTokenIsIgnored() throws Exception {
        mvc.perform(get("/things").param("access_token", "abc"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate",
                        org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("invalid_token"))));
    }
}
