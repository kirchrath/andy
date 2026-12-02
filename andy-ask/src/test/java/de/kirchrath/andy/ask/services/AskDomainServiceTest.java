package de.kirchrath.andy.ask.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.io.ByteArrayResource;

import de.kirchrath.andy.ask.ScriptedChatModel;
import de.kirchrath.andy.ask.config.AskProperties;
import de.kirchrath.andy.ask.dto.AskEventDto;
import de.kirchrath.andy.ask.dto.AskMessageDto;
import de.kirchrath.andy.ask.dto.AskRoleDto;
import de.kirchrath.andy.ask.dto.ElementKindDto;
import de.kirchrath.andy.ask.dto.ElementSearchResultDto;
import de.kirchrath.andy.ask.dto.ElementViewDto;
import de.kirchrath.andy.ask.dto.LifeAreaDto;
import de.kirchrath.andy.ask.inbound.AskTools;
import de.kirchrath.andy.platform.ai.AiProviders;
import de.kirchrath.andy.platform.ai.AreaChatClients;

class AskDomainServiceTest {

    private static final int MAX_TOOL_CALLS = 2;
    private static final int MAX_HISTORY = 3;

    private final ScriptedChatModel model = new ScriptedChatModel();
    private final AiProviders aiProviders = mock(AiProviders.class);
    private final AskQueryApplicationService queries = mock(AskQueryApplicationService.class);
    private final AskProperties properties = new AskProperties(
            ZoneId.of("Europe/Berlin"), MAX_TOOL_CALLS, 50, 500, MAX_HISTORY, new ByteArrayResource("Area {area}".getBytes()));
    private final TimeProvider timeProvider = new TimeProvider();
    private final AskDomainService service = new AskDomainService(
            new AreaChatClients(java.util.Map.of("WORK", ChatClient.builder(model).build())),
            aiProviders,
            properties,
            new AskPromptFactory(properties, timeProvider));
    private final List<AskEventDto> events = new ArrayList<>();
    private final AskTools tools = new AskTools(LifeAreaDto.WORK, queries, MAX_TOOL_CALLS, events::add);

    private final UUID taskId = UUID.randomUUID();

    private static List<AskMessageDto> question(String text) {
        return List.of(new AskMessageDto(AskRoleDto.USER, text));
    }

    private void taskFound() {
        var task = new ElementViewDto(taskId, ElementKindDto.TASK, "Pay the bill", null, null, "OPEN", true, null, null, null,
                null, null, null, null, null, null, null);
        when(queries.search(any(), any())).thenReturn(new ElementSearchResultDto(1, false, List.of(task)));
        when(aiProviders.isConfigured("WORK")).thenReturn(true);
    }

    @Test
    void givenAQuestion_whenTheModelLooksThingsUp_thenTheAnswerStreamsWithItsSourcesAfterwards() {
        // given
        taskFound();
        model.thenToolCall("searchElements", "{\"text\": \"bill\"}")
                .thenText("You have ", "one task [src:" + taskId + "] and [src:" + UUID.randomUUID() + "].");

        // when
        service.ask(LifeAreaDto.WORK, question("What is due?"), tools, events::add);

        // then
        assertThat(events).hasSize(5);
        assertThat(events.get(0)).isInstanceOf(AskEventDto.Step.class);
        assertThat(events.get(1)).isEqualTo(new AskEventDto.Text("You have "));
        assertThat(events.get(2)).isInstanceOf(AskEventDto.Text.class);
        assertThat(events.get(3)).isEqualTo(new AskEventDto.Sources(
                List.of(new de.kirchrath.andy.ask.dto.AskSourceDto(taskId, ElementKindDto.TASK, "Pay the bill"))));
        assertThat(events.get(4)).isEqualTo(new AskEventDto.Done(false));
        assertThat(ScriptedChatModel.toolResults(model.prompts.getLast())).singleElement().asString().contains("Pay the bill");
    }

    @Test
    void givenALongConversation_whenAsking_thenOnlyTheLastMessagesGoToTheModelAfterTheSystemPrompt() {
        // given
        taskFound();
        model.thenText("Fine.");
        var conversation = List.of(
                new AskMessageDto(AskRoleDto.USER, "1"), new AskMessageDto(AskRoleDto.ASSISTANT, "2"),
                new AskMessageDto(AskRoleDto.USER, "3"), new AskMessageDto(AskRoleDto.ASSISTANT, "4"),
                new AskMessageDto(AskRoleDto.USER, "5"));

        // when
        service.ask(LifeAreaDto.WORK, conversation, tools, events::add);

        // then
        var messages = model.prompts.getFirst().getInstructions();
        assertThat(messages).extracting(message -> message.getText()).startsWith("Area WORK").endsWith("3", "4", "5").hasSize(4);
        assertThat(events).last().isEqualTo(new AskEventDto.Done(false));
    }

    @Test
    void givenAnAreaWithoutProvider_whenAsking_thenTheModelIsNotAsked() {
        // given
        when(aiProviders.isConfigured("WORK")).thenReturn(false);

        // when
        service.ask(LifeAreaDto.WORK, question("Hi"), tools, events::add);

        // then
        assertThat(events).singleElement().isInstanceOf(AskEventDto.Error.class)
                .extracting(event -> ((AskEventDto.Error) event).code()).isEqualTo("NOT_CONFIGURED");
        assertThat(model.prompts).isEmpty();
    }

    @Test
    void givenNoQuestionAtTheEnd_whenAsking_thenItIsRejected() {
        // when / then
        assertThatThrownBy(() -> service.ask(LifeAreaDto.WORK, List.of(), tools, events::add))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.ask(LifeAreaDto.WORK, List.of(new AskMessageDto(AskRoleDto.ASSISTANT, "x")), tools, events::add))
                .isInstanceOf(IllegalArgumentException.class);
        verify(aiProviders, never()).isConfigured(any());
    }

    @Test
    void givenAModelWithoutToolSupport_whenAsking_thenTheErrorSaysSo() {
        // given
        when(aiProviders.isConfigured("WORK")).thenReturn(true);
        model.thenFail(new IllegalStateException("registry.ollama.ai/library/tiny does not support tools"));

        // when
        service.ask(LifeAreaDto.WORK, question("Hi"), tools, events::add);

        // then
        assertThat(events).singleElement().isEqualTo(new AskEventDto.Error("NO_TOOL_SUPPORT",
                "registry.ollama.ai/library/tiny does not support tools"));
    }

    @Test
    void givenAFailingModel_whenAsking_thenTheShortenedErrorIsPassedOn() {
        // given
        when(aiProviders.isConfigured("WORK")).thenReturn(true);
        model.thenFail(new IllegalStateException("x".repeat(500)));

        // when
        service.ask(LifeAreaDto.WORK, question("Hi"), tools, events::add);

        // then
        var error = (AskEventDto.Error) events.getFirst();
        assertThat(error.code()).isEqualTo("FAILED");
        assertThat(error.message()).hasSize(300);
    }

    @Test
    void givenAModelThatKeepsCallingTools_whenAsking_thenCallsOverTheBudgetAreRefusedAndTheAnswerIsMarkedAsLimited() {
        // given
        taskFound();
        model.thenToolCall("searchElements", "{}").thenToolCall("searchElements", "{\"text\": \"a\"}")
                .thenToolCall("searchElements", "{\"text\": \"b\"}").thenText("Partly.");

        // when
        service.ask(LifeAreaDto.WORK, question("Everything?"), tools, events::add);

        // then
        verify(queries, org.mockito.Mockito.times(MAX_TOOL_CALLS)).search(any(), any());
        assertThat(ScriptedChatModel.toolResults(model.prompts.getLast()).getLast()).contains("limit reached");
        assertThat(events).last().isEqualTo(new AskEventDto.Done(true));
    }

    @Test
    void givenAModelThatNeverStopsCallingTools_whenAsking_thenTheManagerEndsTheQuestionAsLimited() {
        // given
        taskFound();
        for (var i = 0; i < MAX_TOOL_CALLS + AskDomainService.BACKSTOP + 2; i++) {
            model.thenToolCall("searchElements", "{}");
        }

        // when
        service.ask(LifeAreaDto.WORK, question("Everything?"), tools, events::add);

        // then
        assertThat(events).last().isEqualTo(new AskEventDto.Done(true));
    }

    @Test
    void givenAModelThatSaysNothing_whenAsking_thenTheErrorSaysSo() {
        // given
        when(aiProviders.isConfigured("WORK")).thenReturn(true);
        model.then(prompt -> reactor.core.publisher.Flux.empty());

        // when
        service.ask(LifeAreaDto.WORK, question("Hi"), tools, events::add);

        // then
        assertThat(events).singleElement().isEqualTo(new AskEventDto.Error("NO_ANSWER", "The model gave no answer"));
    }
}
