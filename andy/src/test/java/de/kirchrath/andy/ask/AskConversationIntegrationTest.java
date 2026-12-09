package de.kirchrath.andy.ask;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.analysis.api.TenantChatModel;
import de.kirchrath.andy.analysis.api.TenantChatModels;
import de.kirchrath.andy.ask.data.entity.AskItem;
import de.kirchrath.andy.ask.data.entity.AskKind;
import de.kirchrath.andy.ask.data.entity.AskMessage;
import de.kirchrath.andy.ask.data.entity.AskRole;
import de.kirchrath.andy.ask.services.AskConversationApplicationService;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import reactor.core.publisher.Flux;

/** Conversations of a member; the answer comes as server-sent events and is saved when it is complete. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class AskConversationIntegrationTest {

    private static final String PATH = "/t/{tenantId}/conversations";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private JdbcAggregateTemplate template;

    @Autowired
    private AskConversationApplicationService conversationService;

    @MockitoBean
    private TenantChatModels chatModels;

    @MockitoBean
    private EventPublisher eventPublisher;

    @MockitoBean
    private Push push;

    private final ChatModel model = mock(ChatModel.class);
    private UUID tenantId;
    private UUID userId;
    private String other;

    @BeforeEach
    void prepare() {
        tenantId = UUID.randomUUID();
        userId = UUID.randomUUID();
        other = UUID.randomUUID().toString();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
        when(model.getOptions()).thenReturn(ChatOptions.builder().build());
        when(chatModels.current()).thenReturn(Optional.of(new TenantChatModel(model, 6, 20)));
    }

    private static ChatResponse part(String text) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
    }

    private UUID create() throws Exception {
        var response = mockMvc.perform(member(post(PATH, tenantId), userId.toString()))
                .andExpect(status().isCreated())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.title").value(""))
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(response.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1"));
    }

    private String ask(UUID id, String text) throws Exception {
        var result = mockMvc.perform(member(post(PATH + "/{id}/messages", tenantId, id), userId.toString())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\": \"" + text + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return awaitEnd(result);
    }

    private static String awaitEnd(MvcResult result) throws Exception {
        for (var i = 0; i < 100; i++) {
            var body = result.getResponse().getContentAsString();
            if (body.matches("(?s).*event:(done|error)\\ndata:.+\\n\\n$")) {
                return body;
            }
            Thread.sleep(100);
        }
        return result.getResponse().getContentAsString();
    }

    @Test
    void thatAnAnswerShouldBeStreamedSavedAndShownWithItsSourcesAndTheFirstQuestionShouldNameTheConversation() throws Exception {
        // given
        var item = UUID.randomUUID();
        context.runInTenant(tenantId, () -> template.insert(new AskItem(item, AskKind.TASK, "Pack boxes", "", "OPEN", true,
                OffsetDateTime.parse("2026-04-02T10:00:00+02:00"), null, null, List.of(), 1, OffsetDateTime.now())));
        when(model.stream(any(Prompt.class))).thenReturn(Flux.just(part("Pack "), part("boxes")));
        var id = create();

        // when
        var stream = ask(id, "What is open?");

        // then
        assertThat(stream).contains("event:token").contains("\"text\":\"Pack \"").contains("event:done").contains("\"content\":\"Pack boxes\"");
        mockMvc.perform(member(get(PATH + "/{id}", tenantId, id), userId.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.title").value("What is open?"))
                .andExpect(jsonPath("$.messages.length()").value(2))
                .andExpect(jsonPath("$.messages[0].role").value("MEMBER"))
                .andExpect(jsonPath("$.messages[0].content").value("What is open?"))
                .andExpect(jsonPath("$.messages[1].role").value("ASSISTANT"))
                .andExpect(jsonPath("$.messages[1].content").value("Pack boxes"));
        mockMvc.perform(member(get(PATH, tenantId), userId.toString()))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("What is open?"));
    }

    @Test
    void thatASecondQuestionShouldKeepTheTitleAndALongFirstQuestionShouldBeAbbreviated() throws Exception {
        // given
        when(model.stream(any(Prompt.class))).thenReturn(Flux.just(part("Ok")));
        var id = create();
        var longQuestion = "word ".repeat(40).strip();

        // when
        ask(id, longQuestion);
        when(model.stream(any(Prompt.class))).thenReturn(Flux.just(part("Ok")));
        ask(id, "Second?");

        // then
        mockMvc.perform(member(get(PATH + "/{id}", tenantId, id), userId.toString()))
                .andExpect(jsonPath("$.title").value(longQuestion.substring(0, 79) + "…"))
                .andExpect(jsonPath("$.messages.length()").value(4));
    }

    @Test
    void thatSourcesThatStillExistShouldBeShownAndGoneOnesLeftOut() throws Exception {
        // given
        var item = UUID.randomUUID();
        var id = create();
        context.runInTenant(tenantId, () -> {
            template.insert(new AskItem(item, AskKind.TASK, "Pack boxes", "", "OPEN", true, null, null, null, List.of(), 1, OffsetDateTime.now()));
            template.insert(new AskMessage(UUID.randomUUID(), id, AskRole.ASSISTANT, "See", List.of(item.toString(), UUID.randomUUID().toString()),
                    OffsetDateTime.now(), null));
        });

        // when / then
        mockMvc.perform(member(get(PATH + "/{id}", tenantId, id), userId.toString()))
                .andExpect(jsonPath("$.messages[0].sources.length()").value(1))
                .andExpect(jsonPath("$.messages[0].sources[0].title").value("Pack boxes"))
                .andExpect(jsonPath("$.messages[0].sources[0].kind").value("TASK"));
    }

    @Test
    void thatWithoutASignedInUserNoConversationShouldBeListed() {
        // when / then
        assertThatThrownBy(() -> context.runInTenant(tenantId, conversationService::list)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void thatAFailingAnswerShouldEndWithAnErrorEventAndKeepTheQuestion() throws Exception {
        // given
        when(model.stream(any(Prompt.class))).thenReturn(Flux.error(new IllegalStateException("down")));
        var id = create();

        // when
        var stream = ask(id, "Hello?");

        // then
        assertThat(stream).contains("event:error").doesNotContain("event:done");
        mockMvc.perform(member(get(PATH + "/{id}", tenantId, id), userId.toString()))
                .andExpect(jsonPath("$.messages.length()").value(1));
    }

    @Test
    void thatAQuestionWithoutAnAiProviderShouldBeAConflict() throws Exception {
        // given
        when(chatModels.current()).thenReturn(Optional.empty());
        var id = create();

        // when / then
        mockMvc.perform(member(post(PATH + "/{id}/messages", tenantId, id), userId.toString())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\": \"Hi\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void thatABlankQuestionShouldBeRejected() throws Exception {
        // given
        var id = create();

        // when / then
        mockMvc.perform(member(post(PATH + "/{id}/messages", tenantId, id), userId.toString())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\": \" \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void thatAConversationShouldBeVisibleOnlyToItsOwnerAndDeletable() throws Exception {
        // given
        var id = create();

        // when / then
        mockMvc.perform(member(get(PATH + "/{id}", tenantId, id), other)).andExpect(status().isNotFound());
        mockMvc.perform(member(delete(PATH + "/{id}", tenantId, id), other)).andExpect(status().isNotFound());
        mockMvc.perform(member(get(PATH, tenantId), other)).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(member(delete(PATH + "/{id}", tenantId, id), userId.toString())).andExpect(status().isNoContent());
        mockMvc.perform(member(get(PATH + "/{id}", tenantId, id), userId.toString())).andExpect(status().isNotFound());
    }

    private MockHttpServletRequestBuilder member(MockHttpServletRequestBuilder request, String user) {
        return request.with(jwt().jwt(token -> token.subject(user)
                .claim("andy_tenants", List.of(Map.of("id", tenantId.toString(), "role", "MEMBER")))));
    }
}
