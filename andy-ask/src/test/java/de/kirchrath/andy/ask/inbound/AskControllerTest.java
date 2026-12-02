package de.kirchrath.andy.ask.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import de.kirchrath.andy.ask.EventFactory;
import de.kirchrath.andy.ask.ScriptedChatModel;
import de.kirchrath.andy.ask.config.AskTestConfig;
import de.kirchrath.andy.ask.config.TestcontainersConfig;
import de.kirchrath.andy.ask.data.repository.AskElementRepository;
import de.kirchrath.andy.ask.services.AskProjectionApplicationService;
import de.kirchrath.andy.platform.ai.AiProviders;

@SpringBootTest(webEnvironment = WebEnvironment.MOCK, properties = {"app.kafka.retry.retries=1", "app.kafka.retry.delay=100ms"})
@AutoConfigureMockMvc
@Import({TestcontainersConfig.class, AskTestConfig.class})
class AskControllerTest {

    private static final String QUESTION = """
            {"area": "WORK", "messages": [{"role": "USER", "content": "What is due?"}]}""";

    private final EventFactory events = new EventFactory();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ScriptedChatModel model;

    @Autowired
    private AskElementRepository elements;

    @Autowired
    private AskProjectionApplicationService projection;

    @MockitoBean
    private AiProviders aiProviders;

    @BeforeEach
    void setUp() {
        elements.deleteAll();
        when(aiProviders.isConfigured("WORK")).thenReturn(true);
    }

    private List<String> stream(String body) throws Exception {
        var started = mockMvc.perform(post("/ask").with(jwt()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(request().asyncStarted()).andReturn();
        started.getAsyncResult(10_000);
        var result = mockMvc.perform(asyncDispatch(started)).andExpect(status().isOk()).andReturn();
        return Arrays.stream(result.getResponse().getContentAsString().split("\n"))
                .filter(line -> line.startsWith("data:")).map(line -> line.substring("data:".length())).toList();
    }

    @Test
    void givenAQuestion_whenAsking_thenTheStepsTheAnswerTheSourcesAndTheEndAreStreamed() throws Exception {
        // given
        var id = UUID.randomUUID();
        projection.process(events.task(id, 0, "WORK", "Pay the bill", "OPEN", "2030-12-01T10:00:00Z", null, "tax"));
        projection.process(events.task(UUID.randomUUID(), 0, "PERSONAL", "Private", "OPEN", null, null));
        model.thenToolCall("searchElements", "{\"text\": \"bill\"}").thenText("One task [src:" + id + "].");

        // when
        var data = stream(QUESTION);

        // then
        assertThat(data).hasSize(4);
        assertThat(data.get(0)).contains("\"type\":\"step\"").contains("\"tool\":\"searchElements\"").contains("\"found\":1");
        assertThat(data.get(1)).contains("\"type\":\"text\"").contains("One task");
        assertThat(data.get(2)).contains("\"type\":\"sources\"").contains(id.toString()).contains("Pay the bill");
        assertThat(data.get(3)).contains("\"type\":\"done\"");
    }

    @Test
    void givenAProposal_whenAsking_thenTheCardIsStreamed() throws Exception {
        // given
        model.thenToolCall("proposeCreate", "{\"text\": \"Call the tax adviser\"}").thenText("Proposed.");

        // when
        var data = stream(QUESTION);

        // then
        assertThat(data.get(0)).contains("\"type\":\"proposal\"").contains("\"type\":\"CREATE\"")
                .contains("Call the tax adviser");
    }

    @Test
    void givenAnAreaWithoutProvider_whenAsking_thenTheStreamEndsWithTheError() throws Exception {
        // given
        when(aiProviders.isConfigured("WORK")).thenReturn(false);

        // when
        var data = stream(QUESTION);

        // then
        assertThat(data).singleElement().asString().contains("\"type\":\"error\"").contains("NOT_CONFIGURED");
    }

    @Test
    void givenAConversationThatDoesNotEndWithAQuestion_whenAsking_thenItIsABadRequest() throws Exception {
        // when / then
        mockMvc.perform(post("/ask").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"area\": \"WORK\", \"messages\": [{\"role\": \"ASSISTANT\", \"content\": \"Hi\"}]}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/ask").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"area\": \"WORK\", \"messages\": []}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void givenNoToken_whenAsking_thenItIsUnauthorized() throws Exception {
        // when / then
        mockMvc.perform(post("/ask").contentType(MediaType.APPLICATION_JSON).content(QUESTION))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/ask/status").param("area", "WORK")).andExpect(status().isUnauthorized());
    }

    @Test
    void givenAreas_whenAskingForTheStatus_thenItTellsWhetherTheAreaHasAProvider() throws Exception {
        // given
        when(aiProviders.isConfigured("PERSONAL")).thenReturn(false);

        // when / then
        mockMvc.perform(get("/ask/status").with(jwt()).param("area", "WORK")).andExpect(status().isOk())
                .andExpect(jsonPath("$.configured").value(true));
        mockMvc.perform(get("/ask/status").with(jwt()).param("area", "PERSONAL")).andExpect(status().isOk())
                .andExpect(jsonPath("$.configured").value(false));
    }
}
