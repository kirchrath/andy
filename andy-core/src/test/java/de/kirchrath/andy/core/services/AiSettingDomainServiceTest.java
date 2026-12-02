package de.kirchrath.andy.core.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import de.kirchrath.andy.core.config.AiTestProperties;
import de.kirchrath.andy.core.config.ChatModelTestConfig;
import de.kirchrath.andy.core.converter.AiSettingConverter;
import de.kirchrath.andy.core.converter.AiSettingMapperImpl;
import de.kirchrath.andy.core.converter.LifeAreaConverter;
import de.kirchrath.andy.core.converter.LifeAreaMapperImpl;
import de.kirchrath.andy.core.data.entity.AiProviderType;
import de.kirchrath.andy.core.data.entity.AiSetting;
import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.core.data.entity.EventData;
import de.kirchrath.andy.core.data.entity.EventSource;
import de.kirchrath.andy.core.data.entity.InboundEvent;
import de.kirchrath.andy.core.data.entity.InboundEventStatus;
import de.kirchrath.andy.core.data.repository.AiSettingRepository;
import de.kirchrath.andy.core.data.repository.InboundEventRepository;
import de.kirchrath.andy.core.dto.AiProviderTypeDto;
import de.kirchrath.andy.core.dto.AiSettingDataDto;
import de.kirchrath.andy.core.dto.LifeAreaDto;
import de.kirchrath.andy.core.outbound.AreaChatClients;

class AiSettingDomainServiceTest {

    private final AiSettingRepository repository = mock(AiSettingRepository.class);
    private final AiSecrets secrets = mock(AiSecrets.class);
    private final ChatModel chatModel = mock(ChatModel.class);
    private final InboundEventRepository inboundEventRepository = mock(InboundEventRepository.class);
    private final org.springframework.context.ApplicationEventPublisher eventPublisher =
            mock(org.springframework.context.ApplicationEventPublisher.class);
    private final AiSettingDomainService service = new AiSettingDomainService(
            repository,
            new AiSettingConverter(new AiSettingMapperImpl(), new LifeAreaConverter(new LifeAreaMapperImpl())),
            new LifeAreaConverter(new LifeAreaMapperImpl()),
            secrets,
            clients(),
            new AiTestProperties("Say OK", java.time.Duration.ofSeconds(5)),
            new de.kirchrath.andy.core.outbound.AiTestClient(),
            inboundEventRepository,
            eventPublisher);

    private AreaChatClients clients() {
        ChatModelTestConfig.stubOptions(chatModel);
        return new AreaChatClients(java.util.Map.of(
                LifeArea.WORK, ChatClient.builder(chatModel).build()));
    }

    @Test
    void thatEveryAreaShouldBeListedWithItsSettingAndKeyFlag() {
        // given
        when(repository.findByArea(LifeArea.WORK)).thenReturn(Optional.of(
                AiSetting.builder().area(LifeArea.WORK).type(AiProviderType.OPENAI).model("gpt").build()));
        when(repository.findByArea(LifeArea.PERSONAL)).thenReturn(Optional.empty());
        when(secrets.apiKey(LifeArea.WORK)).thenReturn(Optional.of("key"));
        when(secrets.apiKey(LifeArea.PERSONAL)).thenReturn(Optional.empty());

        // when
        var list = service.findAiSettings();

        // then
        assertThat(list.items()).hasSize(2);
        assertThat(list.items().get(0).data()).isNull();
        assertThat(list.items().get(1).data().model()).isEqualTo("gpt");
        assertThat(list.items().get(1).apiKeySet()).isTrue();
    }

    @Test
    void thatANewSettingShouldBeSaved() {
        // given
        when(repository.findByArea(LifeArea.WORK)).thenReturn(Optional.empty());

        // when
        service.saveAiSetting(LifeAreaDto.WORK, new AiSettingDataDto(AiProviderTypeDto.OLLAMA, "", "llama"));

        // then
        var saved = ArgumentCaptor.forClass(AiSetting.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().area()).isEqualTo(LifeArea.WORK);
        assertThat(saved.getValue().baseUrl()).isNull();
    }

    @Test
    void thatSavingASettingShouldQueueTheFailedInputsOfThisAreaAgain() {
        // given
        var id = java.util.UUID.fromString("7a1c3e5f-9b2d-4f60-8a1b-2c3d4e5f6a7b");
        var failed = new InboundEvent(id, EventSource.MANUAL, null, LifeArea.WORK, null, new EventData("{}"),
                InboundEventStatus.FAILED, 3, null, null, 1L);
        when(repository.findByArea(LifeArea.WORK)).thenReturn(Optional.empty());
        when(inboundEventRepository.findByStatusAndAreaOrderByCreatedDateAsc(InboundEventStatus.FAILED, LifeArea.WORK))
                .thenReturn(java.util.List.of(failed));

        // when
        service.saveAiSetting(LifeAreaDto.WORK, new AiSettingDataDto(AiProviderTypeDto.OLLAMA, null, "llama"));

        // then
        verify(inboundEventRepository).save(failed.withStatus(InboundEventStatus.RECEIVED).withAttempts(0));
        verify(eventPublisher).publishEvent(new de.kirchrath.andy.core.services.InboundEventStatusChangedEvent(id));
    }

    @Test
    void thatAnExistingSettingShouldBeChangedAndKeepItsIdentity() {
        // given
        var existing = AiSetting.builder().id(java.util.UUID.randomUUID()).area(LifeArea.WORK)
                .type(AiProviderType.OLLAMA).model("old").version(3L).build();
        when(repository.findByArea(LifeArea.WORK)).thenReturn(Optional.of(existing));

        // when
        service.saveAiSetting(LifeAreaDto.WORK, new AiSettingDataDto(AiProviderTypeDto.ANTHROPIC, "http://a", "new"));

        // then
        var saved = ArgumentCaptor.forClass(AiSetting.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().id()).isEqualTo(existing.id());
        assertThat(saved.getValue().version()).isEqualTo(3L);
        assertThat(saved.getValue().type()).isEqualTo(AiProviderType.ANTHROPIC);
        assertThat(saved.getValue().model()).isEqualTo("new");
    }

    @Test
    void thatAnAnsweringProviderShouldResultIntoAGoodTest() {
        // given
        when(chatModel.call(any(Prompt.class)))
                .thenReturn(new ChatResponse(java.util.List.of(new Generation(new AssistantMessage("OK")))));

        // when
        var result = service.testAiSetting(LifeAreaDto.WORK);

        // then
        assertThat(result.ok()).isTrue();
        assertThat(result.message()).isEqualTo("OK");
    }

    @Test
    void thatAnEmptyAnswerShouldStillBeAGoodTest() {
        // given
        when(chatModel.call(any(Prompt.class)))
                .thenReturn(new ChatResponse(java.util.List.of(new Generation(new AssistantMessage((String) null)))));

        // when / then
        assertThat(service.testAiSetting(LifeAreaDto.WORK).ok()).isTrue();
    }

    @Test
    void thatAProviderThatFailsShouldResultIntoABadTestWithTheReason() {
        // given
        when(chatModel.call(any(Prompt.class))).thenThrow(new IllegalStateException("connection refused"));

        // when
        var result = service.testAiSetting(LifeAreaDto.WORK);

        // then
        assertThat(result.ok()).isFalse();
        assertThat(result.message()).contains("connection refused");
    }
}
