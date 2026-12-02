package de.kirchrath.andy.core.outbound;

import de.kirchrath.andy.platform.ai.AreaChatClients;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import de.kirchrath.andy.core.config.ChatModelTestConfig;
import de.kirchrath.andy.core.config.TestProperties;
import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.core.data.entity.ProjectProjection;
import de.kirchrath.andy.core.data.entity.ProjectStatus;

class ProjectDecisionClientTest {

    private static final UUID PROJECT_ID = UUID.fromString("7a1c3e5f-9b2d-4f60-8a1b-2c3d4e5f6a7b");

    private final ChatModel chatModel = chatModel();
    private final ChatModel workChatModel = chatModel();
    private final ProjectDecisionClient projectDecisionClient = new ProjectDecisionClient(
            new AreaChatClients(Map.of(
                    "PERSONAL", ChatClient.builder(chatModel).build(),
                    "WORK", ChatClient.builder(workChatModel).build())),
            TestProperties.prompts());

    @Test
    void thatDecidingWithProjectsShouldResultIntoThePromptWithTheirNamesAndTheDecision() {
        // given
        when(chatModel.call(any(Prompt.class)))
                .thenReturn(new ChatResponse(List.of(new Generation(new AssistantMessage(
                        "{\"projectId\": \"" + PROJECT_ID + "\"}")))));
        var projects = List.of(
                project("Move", "Flat in Cologne"),
                project("Taxes", null));

        // when
        var decision = projectDecisionClient.decide(LifeArea.PERSONAL, "Order moving boxes", projects);

        // then
        assertThat(decision.projectId()).isEqualTo(PROJECT_ID);
        var captor = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel).call(captor.capture());
        assertThat(captor.getValue().getContents())
                .contains("Order moving boxes", "Move (Flat in Cologne)", "Taxes")
                .doesNotContain("Taxes (");
        verifyNoInteractions(workChatModel);
    }

    @Test
    void thatDecidingWithoutProjectsShouldResultIntoAPromptWithoutProjectsToProposeAProject() {
        // given
        when(workChatModel.call(any(Prompt.class)))
                .thenReturn(new ChatResponse(List.of(new Generation(new AssistantMessage(
                        "{\"proposal\": {\"name\": \"Relaunch\", \"description\": \"New website\"}}")))));

        // when
        var decision = projectDecisionClient.decide(LifeArea.WORK, "Plan the website relaunch", List.of());

        // then
        assertThat(decision.proposal().name()).isEqualTo("Relaunch");
        var captor = ArgumentCaptor.forClass(Prompt.class);
        verify(workChatModel).call(captor.capture());
        assertThat(captor.getValue().getContents()).contains("(none yet)");
        verifyNoInteractions(chatModel);
    }

    private static ProjectProjection project(String name, String description) {
        return new ProjectProjection(
                null, PROJECT_ID, 1, LifeArea.PERSONAL, name, name.toLowerCase(), description, ProjectStatus.ACTIVE);
    }

    private static ChatModel chatModel() {
        var chatModel = mock(ChatModel.class);
        ChatModelTestConfig.stubOptions(chatModel);
        return chatModel;
    }
}
