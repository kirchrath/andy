package de.kirchrath.andy.core.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;

import de.kirchrath.andy.core.config.ClassificationProperties;
import de.kirchrath.andy.core.converter.AndyElementTypeConverter;
import de.kirchrath.andy.core.converter.AndyElementTypeMapperImpl;
import de.kirchrath.andy.core.data.entity.EventData;
import de.kirchrath.andy.core.data.entity.EventSource;
import de.kirchrath.andy.core.data.entity.InboundEvent;
import de.kirchrath.andy.core.data.entity.InboundEventStatus;
import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.core.data.entity.AndyElementType;
import de.kirchrath.andy.core.data.entity.OutboundEvent;
import de.kirchrath.andy.core.data.entity.OutboundEventStatus;
import de.kirchrath.andy.core.data.repository.InboundEventRepository;
import de.kirchrath.andy.core.data.repository.OutboundEventRepository;
import de.kirchrath.andy.core.dto.AuditDto;
import de.kirchrath.andy.core.dto.ClassificationResultDto;
import de.kirchrath.andy.core.dto.ProjectProposalDataDto;
import de.kirchrath.andy.core.dto.ProjectProposalEventDto;
import de.kirchrath.andy.core.dto.LifeAreaDto;
import de.kirchrath.andy.core.dto.AndyElementTypeDto;
import de.kirchrath.andy.core.dto.ManualInputDataDto;
import de.kirchrath.andy.platform.ai.AiProviders;
import de.kirchrath.andy.core.exception.AiNotConfiguredException;
import de.kirchrath.andy.core.outbound.ElementClassificationClient;
import de.kirchrath.andy.core.outbound.ProjectProposalPublisher;
import tools.jackson.databind.json.JsonMapper;

class ClassificationDomainServiceTest {

    private static final UUID INBOUND_EVENT_ID = UUID.fromString("3f2b9c1d-7e6a-4b5c-9d8e-1a2b3c4d5e6f");
    private static final OffsetDateTime RECEIVED_AT = OffsetDateTime.parse("2026-11-24T10:00:00+01:00");

    private final InboundEventRepository inboundEventRepository = mock(InboundEventRepository.class);
    private final OutboundEventRepository outboundEventRepository = mock(OutboundEventRepository.class);
    private final ElementClassificationClient elementClassificationClient = mock(ElementClassificationClient.class);
    private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
    private final ProjectAssigner projectAssigner = mock(ProjectAssigner.class);
    private final ProjectProposalPublisher projectProposalPublisher = mock(ProjectProposalPublisher.class);
    private final AiProviders aiProviders = mock(AiProviders.class);
    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final List<ElementProcessor<Object, ?, ?>> processors = processors();
    private final ClassificationDomainService classificationDomainService = new ClassificationDomainService(
            inboundEventRepository,
            outboundEventRepository,
            elementClassificationClient,
            List.copyOf(processors),
            new AndyElementTypeConverter(new AndyElementTypeMapperImpl()),
            new InboundEventReader(jsonMapper, new TimeProvider()),
            new ClassificationProperties(Duration.ofSeconds(30), 10, 3),
            eventPublisher,
            projectAssigner,
            projectProposalPublisher,
            aiProviders);

    @BeforeEach
    void setUp() {
        when(aiProviders.isConfigured(any())).thenReturn(true);
        when(projectAssigner.assign(any(), any())).thenReturn(new ProjectAssignment(null, null));
        when(outboundEventRepository.save(any()))
                .thenAnswer(invocation -> invocation.<OutboundEvent>getArgument(0).withId(UUID.randomUUID()));
    }

    @Test
    void thatFindingEventsToClassifyShouldResultIntoTheIdsOfTheOldestReceivedEventsOfOneBatch() {
        // given
        var inboundEvent = inboundEvent(new ManualInputDataDto("Something", LifeAreaDto.PERSONAL, null, null), 0);
        when(inboundEventRepository.findByStatusAndAreaInOrderByCreatedDateAsc(
                        InboundEventStatus.RECEIVED, List.of(LifeArea.PERSONAL, LifeArea.WORK), Limit.of(10)))
                .thenReturn(List.of(inboundEvent));

        // when
        var found = classificationDomainService.findInboundEventIdsToClassify();

        // then
        assertThat(found).containsExactly(INBOUND_EVENT_ID);
    }

    @Test
    void thatAnAreaWithoutAiProviderShouldResultIntoNoEventsOfThisAreaToClassify() {
        // given
        when(aiProviders.isConfigured("WORK")).thenReturn(false);
        var inboundEvent = inboundEvent(new ManualInputDataDto("Something", LifeAreaDto.PERSONAL, null, null), 0);
        when(inboundEventRepository.findByStatusAndAreaInOrderByCreatedDateAsc(
                        InboundEventStatus.RECEIVED, List.of(LifeArea.PERSONAL), Limit.of(10)))
                .thenReturn(List.of(inboundEvent));

        // when
        var found = classificationDomainService.findInboundEventIdsToClassify();

        // then
        assertThat(found).containsExactly(INBOUND_EVENT_ID);
    }

    @Test
    void thatNoAreaWithAiProviderShouldResultIntoNothingToClassify() {
        // given
        when(aiProviders.isConfigured(any())).thenReturn(false);

        // when / then
        assertThat(classificationDomainService.findInboundEventIdsToClassify()).isEmpty();
        verify(inboundEventRepository, never()).findByStatusAndAreaInOrderByCreatedDateAsc(any(), any(), any());
    }

    @Test
    void thatAnAreaWithoutAiProviderAtTheTimeOfClassifyingShouldResultIntoAWaitingEventWithoutAnAttempt() {
        // given
        storedInboundEvent(new ManualInputDataDto("Something", LifeAreaDto.PERSONAL, null, null), 0);
        when(elementClassificationClient.classify(any(), any(), any()))
                .thenThrow(new AiNotConfiguredException("No AI provider chosen"));

        // when
        classificationDomainService.classify(INBOUND_EVENT_ID);

        // then
        verify(inboundEventRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void thatClassifyingAnInputShouldResultIntoQualifiedStoredAndPublishedElementsAndAnAnalyzedInboundEvent() {
        // given
        var inboundEvent = storedInboundEvent(new ManualInputDataDto("Dentist on Tuesday, buy a gift before", LifeAreaDto.PERSONAL, null, null), 0);
        when(elementClassificationClient.classify(LifeArea.PERSONAL, "Dentist on Tuesday, buy a gift before", null)).thenReturn(
                new ClassificationResultDto(List.of(AndyElementTypeDto.APPOINTMENT, AndyElementTypeDto.TASK)));
        var appointmentData = qualifies(AndyElementType.APPOINTMENT);
        var taskData = qualifies(AndyElementType.TASK);

        // when
        classificationDomainService.classify(INBOUND_EVENT_ID);

        // then
        var outboundEvents = savedOutboundEvents(2);
        assertThat(outboundEvents).extracting(OutboundEvent::type)
                .containsExactly(AndyElementType.APPOINTMENT, AndyElementType.TASK);
        assertThat(outboundEvents).allSatisfy(outboundEvent -> {
            assertThat(outboundEvent.inboundEventId()).isEqualTo(INBOUND_EVENT_ID);
            assertThat(outboundEvent.status()).isEqualTo(OutboundEventStatus.PUBLISHED);
            assertThat(outboundEvent.area()).isEqualTo(LifeArea.PERSONAL);
            assertThat(outboundEvent.originSource()).isEqualTo(EventSource.MANUAL);
            assertThat(outboundEvent.originFrom()).isNull();
            assertThat(outboundEvent.originSubject()).isNull();
        });
        verify(processor(AndyElementType.APPOINTMENT)).storeAndPublish(any(), eq(appointmentData));
        verify(processor(AndyElementType.TASK)).storeAndPublish(any(), eq(taskData));
        verify(inboundEventRepository).save(inboundEvent.withStatus(InboundEventStatus.ANALYZED));
        verify(eventPublisher).publishEvent(new InboundEventStatusChangedEvent(INBOUND_EVENT_ID));
    }

    @Test
    void thatClassifyingAnEmailShouldResultIntoElementsWithSenderAndSubjectAsOrigin() {
        // given
        var email = new de.kirchrath.andy.core.dto.mail.EmailEventDataDto()
                .subject("Invoice 4711")
                .from("Power company <billing@power.test>")
                .to(List.of("me@andy.test"))
                .attachments(List.of())
                .text("Please pay by Friday.")
                .textTruncated(false)
                .receivedDate(RECEIVED_AT);
        var inboundEvent = new InboundEvent(INBOUND_EVENT_ID, EventSource.MAIL, UUID.randomUUID(), LifeArea.PERSONAL,
                null, new EventData(jsonMapper.writeValueAsString(email)),
                InboundEventStatus.RECEIVED, 0, RECEIVED_AT, RECEIVED_AT, 0L);
        when(inboundEventRepository.findById(INBOUND_EVENT_ID)).thenReturn(Optional.of(inboundEvent));
        when(elementClassificationClient.classify(any(), any(), any()))
                .thenReturn(new ClassificationResultDto(List.of(AndyElementTypeDto.TASK)));
        // The reference time of an email is its arrival in the offset of the server.
        when(processor(AndyElementType.TASK).qualify(eq(LifeArea.PERSONAL), any(), any())).thenReturn(List.of("TASK data"));

        // when
        classificationDomainService.classify(INBOUND_EVENT_ID);

        // then
        assertThat(savedOutboundEvents(1)).allSatisfy(outboundEvent -> {
            assertThat(outboundEvent.originSource()).isEqualTo(EventSource.MAIL);
            assertThat(outboundEvent.originFrom()).isEqualTo("Power company <billing@power.test>");
            assertThat(outboundEvent.originSubject()).isEqualTo("Invoice 4711");
        });
    }

    @Test
    void thatClassifyingAnInputWithAProjectProposalShouldResultIntoThePublishedProposalAndElementsOfTheProject() {
        // given
        storedInboundEvent(new ManualInputDataDto("Plan the relaunch", LifeAreaDto.WORK, null, null), 0);
        var projectId = UUID.fromString("7a1c3e5f-9b2d-4f60-8a1b-2c3d4e5f6a7b");
        var proposal = new ProjectProposalEventDto(
                projectId,
                new AuditDto(RECEIVED_AT, RECEIVED_AT, 0L),
                new ProjectProposalDataDto("Relaunch", null, LifeAreaDto.WORK));
        when(elementClassificationClient.classify(any(), any(), any()))
                .thenReturn(new ClassificationResultDto(List.of(AndyElementTypeDto.TASK)));
        qualifies(AndyElementType.TASK);
        when(projectAssigner.assign(any(), any())).thenReturn(new ProjectAssignment(projectId, proposal));

        // when
        classificationDomainService.classify(INBOUND_EVENT_ID);

        // then
        verify(projectProposalPublisher).publish(proposal);
        assertThat(savedOutboundEvents(1)).allSatisfy(
                outboundEvent -> assertThat(outboundEvent.projectId()).isEqualTo(projectId));
    }

    @Test
    void thatClassifyingAnInputWithoutElementsShouldResultIntoNoProjectDecision() {
        // given
        storedInboundEvent(new ManualInputDataDto("Advertising", LifeAreaDto.PERSONAL, null, null), 0);
        when(elementClassificationClient.classify(any(), any(), any())).thenReturn(new ClassificationResultDto(List.of()));

        // when
        classificationDomainService.classify(INBOUND_EVENT_ID);

        // then
        verifyNoInteractions(projectAssigner, projectProposalPublisher);
    }

    @Test
    void thatATypeWithoutResultShouldBeSkippedWhileAnotherTypeHasOne() {
        // given
        storedInboundEvent(new ManualInputDataDto("Pay the bill", LifeAreaDto.PERSONAL, null, null), 0);
        when(elementClassificationClient.classify(any(), any(), any()))
                .thenReturn(new ClassificationResultDto(List.of(AndyElementTypeDto.APPOINTMENT, AndyElementTypeDto.TASK)));
        when(processor(AndyElementType.APPOINTMENT).qualify(any(), any(), any())).thenReturn(List.of());
        when(processor(AndyElementType.TASK).qualify(any(), any(), any())).thenReturn(List.of("task"));

        // when
        classificationDomainService.classify(INBOUND_EVENT_ID);

        // then
        assertThat(savedOutboundEvents(1)).extracting(OutboundEvent::type).containsExactly(AndyElementType.TASK);
        verify(processor(AndyElementType.APPOINTMENT), never()).storeAndPublish(any(), any());
        verify(processor(AndyElementType.TASK)).storeAndPublish(any(), eq("task"));
    }

    @Test
    void thatNoResultOfAnyTypeShouldResultIntoAFailedAttempt() {
        // given
        var inboundEvent = storedInboundEvent(new ManualInputDataDto("Something", LifeAreaDto.PERSONAL, null, null), 0);
        when(elementClassificationClient.classify(any(), any(), any()))
                .thenReturn(new ClassificationResultDto(List.of(AndyElementTypeDto.APPOINTMENT)));
        when(processor(AndyElementType.APPOINTMENT).qualify(any(), any(), any())).thenReturn(List.of());

        // when
        classificationDomainService.classify(INBOUND_EVENT_ID);

        // then
        verify(outboundEventRepository, never()).save(any());
        verify(inboundEventRepository).save(inboundEvent.withAttempts(1).withStatus(InboundEventStatus.RECEIVED));
    }

    @Test
    void thatClassifyingAnInputWithSeveralElementsOfOneTypeShouldResultIntoOneElementEach() {
        // given
        storedInboundEvent(new ManualInputDataDto("Dentist on Monday, hairdresser on Friday", LifeAreaDto.PERSONAL, null, null), 0);
        when(elementClassificationClient.classify(LifeArea.PERSONAL, "Dentist on Monday, hairdresser on Friday", null))
                .thenReturn(new ClassificationResultDto(List.of(AndyElementTypeDto.APPOINTMENT)));
        when(processor(AndyElementType.APPOINTMENT).qualify(eq(LifeArea.PERSONAL), any(), eq(RECEIVED_AT)))
                .thenReturn(List.of("dentist", "hairdresser"));

        // when
        classificationDomainService.classify(INBOUND_EVENT_ID);

        // then
        assertThat(savedOutboundEvents(2)).extracting(OutboundEvent::type)
                .containsExactly(AndyElementType.APPOINTMENT, AndyElementType.APPOINTMENT);
        verify(processor(AndyElementType.APPOINTMENT)).storeAndPublish(any(), eq("dentist"));
        verify(processor(AndyElementType.APPOINTMENT)).storeAndPublish(any(), eq("hairdresser"));
    }

    @ParameterizedTest
    @EnumSource(AndyElementTypeDto.class)
    void thatClassifyingAnInputWithTypeHintShouldResultIntoAnElementOfTheHintedType(AndyElementTypeDto typeHint) {
        // given
        storedInboundEvent(new ManualInputDataDto("Something", LifeAreaDto.PERSONAL, null, typeHint), 0);
        when(elementClassificationClient.classify(LifeArea.PERSONAL, "Something", typeHint)).thenReturn(new ClassificationResultDto(List.of()));
        var type = AndyElementType.valueOf(typeHint.name());
        var data = qualifies(type);

        // when
        classificationDomainService.classify(INBOUND_EVENT_ID);

        // then
        assertThat(savedOutboundEvents(1)).extracting(OutboundEvent::type).containsExactly(type);
        verify(processor(type)).storeAndPublish(any(), eq(data));
    }

    @Test
    void thatClassifyingWithAResultWithoutTypesShouldResultIntoNoElementAndAnAnalyzedInboundEvent() {
        // given
        var inboundEvent = storedInboundEvent(new ManualInputDataDto("Something", LifeAreaDto.PERSONAL, null, null), 0);
        when(elementClassificationClient.classify(LifeArea.PERSONAL, "Something", null)).thenReturn(new ClassificationResultDto(null));

        // when
        classificationDomainService.classify(INBOUND_EVENT_ID);

        // then
        verify(outboundEventRepository, never()).save(any());
        verify(inboundEventRepository).save(inboundEvent.withStatus(InboundEventStatus.ANALYZED));
    }

    @Test
    void thatClassifyingWithoutResultShouldResultIntoNoElementAndAnAnalyzedInboundEvent() {
        // given
        var inboundEvent = storedInboundEvent(new ManualInputDataDto("Something", LifeAreaDto.PERSONAL, null, null), 0);
        when(elementClassificationClient.classify(LifeArea.PERSONAL, "Something", null)).thenReturn(null);

        // when
        classificationDomainService.classify(INBOUND_EVENT_ID);

        // then
        verify(outboundEventRepository, never()).save(any());
        verify(inboundEventRepository).save(inboundEvent.withStatus(InboundEventStatus.ANALYZED));
    }

    @Test
    void thatAFailingQualificationShouldResultIntoNoElementAndAnIncreasedAttempt() {
        // given
        var inboundEvent = storedInboundEvent(new ManualInputDataDto("Something", LifeAreaDto.PERSONAL, null, AndyElementTypeDto.NOTE), 0);
        when(elementClassificationClient.classify(LifeArea.PERSONAL, "Something", AndyElementTypeDto.NOTE))
                .thenReturn(new ClassificationResultDto(List.of()));
        when(processor(AndyElementType.NOTE).qualify(LifeArea.PERSONAL, "Something", RECEIVED_AT))
                .thenThrow(new IllegalStateException("No NOTE data could be extracted"));

        // when
        classificationDomainService.classify(INBOUND_EVENT_ID);

        // then
        verify(outboundEventRepository, never()).save(any());
        verify(processor(AndyElementType.NOTE), never()).storeAndPublish(any(), any());
        verify(inboundEventRepository).save(inboundEvent.withAttempts(1).withStatus(InboundEventStatus.RECEIVED));
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void thatAFailingClassificationAtTheLastAttemptShouldResultIntoAFailedInboundEvent() {
        // given
        var inboundEvent = storedInboundEvent(new ManualInputDataDto("Something", LifeAreaDto.PERSONAL, null, null), 2);
        when(elementClassificationClient.classify(LifeArea.PERSONAL, "Something", null))
                .thenThrow(new IllegalStateException("provider unavailable"));

        // when
        classificationDomainService.classify(INBOUND_EVENT_ID);

        // then
        verify(outboundEventRepository, never()).save(any());
        verify(inboundEventRepository).save(inboundEvent.withAttempts(3).withStatus(InboundEventStatus.FAILED));
        verify(eventPublisher).publishEvent(new InboundEventStatusChangedEvent(INBOUND_EVENT_ID));
    }

    @SuppressWarnings("unchecked")
    private static List<ElementProcessor<Object, ?, ?>> processors() {
        return Arrays.stream(AndyElementType.values()).<ElementProcessor<Object, ?, ?>>map(type -> {
            ElementProcessor<Object, ?, ?> processor = mock(ElementProcessor.class);
            when(processor.type()).thenReturn(type);
            return processor;
        }).toList();
    }

    private ElementProcessor<Object, ?, ?> processor(AndyElementType type) {
        return processors.stream().filter(processor -> processor.type() == type).findFirst().orElseThrow();
    }

    private Object qualifies(AndyElementType type) {
        var data = type.name() + " data";
        when(processor(type).qualify(eq(LifeArea.PERSONAL), any(), eq(RECEIVED_AT))).thenReturn(List.of(data));
        return data;
    }

    private InboundEvent inboundEvent(ManualInputDataDto input, int attempts) {
        return new InboundEvent(INBOUND_EVENT_ID, EventSource.MANUAL, null, LifeArea.PERSONAL,
                null, new EventData(jsonMapper.writeValueAsString(input)),
                InboundEventStatus.RECEIVED, attempts, RECEIVED_AT, RECEIVED_AT, 0L);
    }

    private InboundEvent storedInboundEvent(ManualInputDataDto input, int attempts) {
        var inboundEvent = inboundEvent(input, attempts);
        when(inboundEventRepository.findById(INBOUND_EVENT_ID)).thenReturn(Optional.of(inboundEvent));
        return inboundEvent;
    }

    private List<OutboundEvent> savedOutboundEvents(int count) {
        var captor = ArgumentCaptor.forClass(OutboundEvent.class);
        verify(outboundEventRepository, times(count)).save(captor.capture());
        return captor.getAllValues();
    }
}
