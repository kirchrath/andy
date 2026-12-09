package de.kirchrath.andy.ask;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.core.io.ByteArrayResource;

import de.kirchrath.andy.analysis.api.TenantChatModel;
import de.kirchrath.andy.ask.config.AskProperties;
import de.kirchrath.andy.ask.inbound.AskAssistant;
import de.kirchrath.andy.ask.inbound.AskTurn;
import de.kirchrath.andy.ask.services.AskApplicationService;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TimeProvider;
import reactor.core.publisher.Flux;

class AskAssistantTest {

    private final ChatModel model = mock(ChatModel.class);
    private final TimeProvider time = mock(TimeProvider.class);
    private final AskProperties properties = new AskProperties(ZoneId.of("Europe/Berlin"), true,
            new ByteArrayResource("Today {today} {zone} {language}".getBytes()), Duration.ofSeconds(5), 2);
    private final AskAssistant assistant = new AskAssistant(properties, mock(TenantContext.class), mock(AskApplicationService.class), time);

    private static ChatResponse part(String text) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
    }

    @Test
    void thatTheAnswerShouldComeInPartsAfterTheSystemPromptAndTheLastTurnsOfTheHistory() {
        // given
        when(time.now()).thenReturn(OffsetDateTime.parse("2026-03-01T23:30:00Z"));
        when(model.getOptions()).thenReturn(org.springframework.ai.chat.prompt.ChatOptions.builder().build());
        when(model.stream(any(Prompt.class))).thenReturn(Flux.just(part("Hel"), part("lo")));
        var history = List.of(new AskTurn(true, "old question"), new AskTurn(false, "old answer"), new AskTurn(true, "question 2"));

        // when
        var answer = assistant.ask(new TenantChatModel(model, 6, 20), UUID.randomUUID(), history, "now?", Locale.GERMAN);
        var tokens = answer.tokens().collectList().block();

        // then
        assertThat(tokens).containsExactly("Hel", "lo");
        assertThat(answer.sources().get()).isEmpty();
        var prompt = ArgumentCaptor.forClass(Prompt.class);
        verify(model).stream(prompt.capture());
        var texts = prompt.getValue().getInstructions().stream().map(message -> message.getText()).toList();
        assertThat(texts).containsExactly("Today 2026-03-02 Europe/Berlin German", "old answer", "question 2", "now?");
    }
}
