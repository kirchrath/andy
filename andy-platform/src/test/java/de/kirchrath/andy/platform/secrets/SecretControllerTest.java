package de.kirchrath.andy.platform.secrets;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import de.kirchrath.andy.platform.security.SecurityTestApplication;

@SpringBootTest(
        classes = SecurityTestApplication.class,
        properties = {"andy.mode=local", "andy.security.local-token=s3cret"})
@AutoConfigureMockMvc
class SecretControllerTest {

    @Autowired
    MockMvc mvc;

    private static RequestPostProcessor local() {
        return request -> {
            request.setServerName("localhost");
            request.addHeader("Authorization", "Bearer s3cret");
            return request;
        };
    }

    @Test
    void givenNoToken_whenSettingASecret_thenUnauthorized() throws Exception {
        mvc.perform(put("/settings/secrets/ai.WORK").contentType(MediaType.APPLICATION_JSON).content("{\"value\":\"k\"}")
                        .with(request -> {
                            request.setServerName("localhost");
                            return request;
                        }))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void givenASecret_whenListing_thenOnlyTheNameIsShownAndTheSecretCanBeDeleted() throws Exception {
        // when
        mvc.perform(put("/settings/secrets/ai.WORK").with(local()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"value\":\"key\"}"))
                .andExpect(status().isNoContent());

        // then
        mvc.perform(get("/settings/secrets").with(local()))
                .andExpect(status().isOk())
                .andExpect(content().json("[\"ai.WORK\"]"));
        mvc.perform(delete("/settings/secrets/ai.WORK").with(local())).andExpect(status().isNoContent());
        mvc.perform(delete("/settings/secrets/ai.WORK").with(local())).andExpect(status().isNotFound());
    }

    @Test
    void givenAnInvalidNameOrValue_whenSettingASecret_thenBadRequest() throws Exception {
        mvc.perform(put("/settings/secrets/a b").with(local()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"value\":\"key\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/settings/secrets/ok").with(local()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"value\":\" \"}"))
                .andExpect(status().isBadRequest());
    }
}
