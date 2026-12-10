package de.kirchrath.andy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/** The API of the local edition, which has endpoints the server does not (e.g. the management of the tenants). */
@SpringBootTest(properties = {"andy.mode=local", "andy.security.local-token=openapi"})
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class GenerateLocalOpenApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void thatGeneratingTheApiDocsOfTheLocalEditionShouldResultIntoAnOpenApiFile() throws Exception {
        // given
        var openApiFile = Path.of("openapi-local.yaml");

        // when
        var apiDocs = mockMvc.perform(get("/v3/api-docs.yaml").with(request -> {
                    request.setRemoteAddr("127.0.0.1");
                    request.setServerName("127.0.0.1");
                    return request;
                }))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        Files.writeString(openApiFile, apiDocs);

        // then
        assertThat(apiDocs).contains("operationId: createTenant", "operationId: renameTenant", "operationId: deleteTenant");
    }
}
