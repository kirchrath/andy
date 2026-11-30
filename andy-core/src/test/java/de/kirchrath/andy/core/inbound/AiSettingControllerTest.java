package de.kirchrath.andy.core.inbound;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import de.kirchrath.andy.core.config.ChatModelTestConfig;
import de.kirchrath.andy.core.config.TestcontainersConfig;
import de.kirchrath.andy.core.data.repository.AiSettingRepository;
import de.kirchrath.andy.platform.secrets.SecretStore;

@SpringBootTest(properties = {
    "andy.mode=local",
    "andy.security.local-token=t0k",
    "spring.autoconfigure.exclude=org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration",
    "app.classification.interval=1h",
    "spring.ai.model.chat=none"
})
@AutoConfigureMockMvc
@Import({TestcontainersConfig.class, ChatModelTestConfig.class})
class AiSettingControllerTest {

    private static final String BEARER = "Bearer t0k";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AiSettingRepository aiSettingRepository;

    @Autowired
    private SecretStore secretStore;

    @Autowired
    private ChatModel chatModel;

    @BeforeEach
    void clean() {
        aiSettingRepository.deleteAll();
        secretStore.remove("ai.WORK");
        reset(chatModel);
        ChatModelTestConfig.stubOptions(chatModel);
    }

    @Test
    void thatWithoutSettingsEveryAreaShouldHaveNoProviderAndWithoutTokenTheAnswerShouldBe401() throws Exception {
        // when / then
        mockMvc.perform(get("/settings/ai")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/settings/ai").header("Authorization", BEARER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].data").doesNotExist())
                .andExpect(jsonPath("$.items[0].apiKeySet").value(false));
    }

    @Test
    void thatASavedSettingAndAHandedOverKeyShouldShowUpInTheList() throws Exception {
        // when
        mockMvc.perform(put("/settings/secrets/ai.WORK").header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"value\":\"secret\"}"))
                .andExpect(status().isNoContent());
        mockMvc.perform(put("/settings/ai/WORK").header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"ANTHROPIC\",\"baseUrl\":\"\",\"model\":\"claude\"}"))
                .andExpect(status().isNoContent());

        // then
        mockMvc.perform(get("/settings/ai").header("Authorization", BEARER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.area=='WORK')].data.model").value("claude"))
                .andExpect(jsonPath("$.items[?(@.area=='WORK')].apiKeySet").value(true))
                .andExpect(jsonPath("$.items[?(@.area=='PERSONAL')].apiKeySet").value(false));
    }

    @Test
    void thatASettingWithoutModelShouldBeRefused() throws Exception {
        mockMvc.perform(put("/settings/ai/WORK").header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\":\"OLLAMA\",\"model\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void thatTheTestOfAWorkingSettingShouldAnswerOkAndOfAMissingSettingWithTheReason() throws Exception {
        // given
        mockMvc.perform(put("/settings/ai/WORK").header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"OLLAMA\",\"model\":\"llama3\"}"))
                .andExpect(status().isNoContent());
        when(chatModel.call(any(Prompt.class)))
                .thenReturn(new ChatResponse(List.of(new Generation(new AssistantMessage("OK")))));

        // when / then
        mockMvc.perform(post("/settings/ai/WORK/test").header("Authorization", BEARER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.message").value("OK"));
        mockMvc.perform(post("/settings/ai/PERSONAL/test").header("Authorization", BEARER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(false));
    }
}
