package de.kirchrath.andy.core.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import de.kirchrath.andy.core.converter.InboundEventConverter;
import de.kirchrath.andy.core.converter.InboundEventMapperImpl;
import de.kirchrath.andy.core.converter.LifeAreaConverter;
import de.kirchrath.andy.core.converter.LifeAreaMapperImpl;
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
import de.kirchrath.andy.core.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.core.data.entity.ProjectProjection;
import de.kirchrath.andy.core.data.entity.ProjectStatus;
import de.kirchrath.andy.core.exception.ProjectNotAllowedException;
import de.kirchrath.andy.core.dto.ElementReferenceDto;
import de.kirchrath.andy.core.exception.InboundEventNotFailedException;
import de.kirchrath.andy.core.exception.InboundEventNotFoundException;
import de.kirchrath.andy.core.dto.InboundEventSourceDto;
import de.kirchrath.andy.core.dto.InboundEventStatusDto;
import de.kirchrath.andy.core.dto.LifeAreaDto;
import de.kirchrath.andy.core.dto.AndyElementTypeDto;
import de.kirchrath.andy.core.dto.ManualInputDataDto;
import de.kirchrath.andy.core.dto.mail.EmailEventDataDto;
import de.kirchrath.andy.core.dto.mail.EmailEventDto;
import tools.jackson.databind.json.JsonMapper;

class InboundEventDomainServiceTest {

    private static final UUID ID = UUID.fromString("0b8f3a52-5a0e-4d7f-9f43-2f1c7f0f4a11");
    private static final UUID EMAIL_ID = UUID.fromString("5e6f7a8b-9c0d-4e1f-a2b3-c4d5e6f7a8b9");
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-11-25T10:00:00+01:00");

    private final InboundEventRepository inboundEventRepository = mock(InboundEventRepository.class);
    private final OutboundEventRepository outboundEventRepository = mock(OutboundEventRepository.class);
    private final ProjectProjectionRepository projectProjectionRepository = mock(ProjectProjectionRepository.class);
    private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final InboundEventDomainService inboundEventDomainService = new InboundEventDomainService(
            inboundEventRepository,
            outboundEventRepository,
            projectProjectionRepository,
            new InboundEventConverter(new InboundEventMapperImpl()),
            new InboundEventReader(jsonMapper, new TimeProvider()),
            new LifeAreaConverter(new LifeAreaMapperImpl()),
            jsonMapper,
            eventPublisher);

    private InboundEvent eventWithStatus(UUID id, InboundEventStatus status) {
        return new InboundEvent(id, EventSource.MANUAL, null, LifeArea.WORK, null, new EventData("{}"), status, 3,
                java.time.OffsetDateTime.parse("2026-11-24T10:00:00+01:00"),
                java.time.OffsetDateTime.parse("2026-11-24T10:00:00+01:00"), 1L);
    }

    @Test
    void thatRetryingAFailedInboundEventShouldResultIntoAReceivedEventWithFreshAttempts() {
        // given
        var id = UUID.fromString("7a1c3e5f-9b2d-4f60-8a1b-2c3d4e5f6a7b");
        when(inboundEventRepository.findById(id)).thenReturn(Optional.of(eventWithStatus(id, InboundEventStatus.FAILED)));

        // when
        inboundEventDomainService.retryInboundEvent(id);

        // then
        verify(inboundEventRepository).save(eventWithStatus(id, InboundEventStatus.RECEIVED).withAttempts(0));
        verify(eventPublisher).publishEvent(new InboundEventStatusChangedEvent(id));
    }

    @Test
    void thatRetryingAnInboundEventThatDidNotFailOrDoesNotExistShouldBeRefused() {
        // given
        var analyzed = UUID.fromString("7a1c3e5f-9b2d-4f60-8a1b-2c3d4e5f6a7c");
        var unknown = UUID.fromString("7a1c3e5f-9b2d-4f60-8a1b-2c3d4e5f6a7d");
        when(inboundEventRepository.findById(analyzed))
                .thenReturn(Optional.of(eventWithStatus(analyzed, InboundEventStatus.ANALYZED)));
        when(inboundEventRepository.findById(unknown)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> inboundEventDomainService.retryInboundEvent(analyzed))
                .isInstanceOf(InboundEventNotFailedException.class);
        assertThatThrownBy(() -> inboundEventDomainService.retryInboundEvent(unknown))
                .isInstanceOf(InboundEventNotFoundException.class);
        verify(inboundEventRepository, never()).save(any());
    }

    @Test
    void thatCreatingAManualInboundEventShouldResultIntoAStoredReceivedEventAndItsReference() {
        // given
        when(inboundEventRepository.save(any()))
                .thenAnswer(invocation -> invocation.<InboundEvent>getArgument(0).withId(ID));
        var input = new ManualInputDataDto("Pay the electricity bill", LifeAreaDto.PERSONAL, null, AndyElementTypeDto.TASK);

        // when
        var reference = inboundEventDomainService.createManualInboundEvent(input);

        // then
        assertThat(reference.id()).isEqualTo(ID);
        var captor = ArgumentCaptor.forClass(InboundEvent.class);
        verify(inboundEventRepository).save(captor.capture());
        var stored = captor.getValue();
        assertThat(stored.id()).isNull();
        assertThat(stored.source()).isEqualTo(EventSource.MANUAL);
        assertThat(stored.sourceId()).isNull();
        assertThat(stored.area()).isEqualTo(LifeArea.PERSONAL);
        assertThat(jsonMapper.readValue(stored.data().json(), ManualInputDataDto.class)).isEqualTo(input);
        assertThat(stored.status()).isEqualTo(InboundEventStatus.RECEIVED);
        assertThat(stored.attempts()).isZero();
        assertThat(stored.createdDate()).isNull();
        assertThat(stored.lastModifiedDate()).isNull();
        assertThat(stored.version()).isNull();
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void thatCreatingAManualInboundEventWithAnUnknownOrUsableProjectShouldResultIntoAStoredEventWithTheProject() {
        // given
        var projectId = UUID.fromString("7a1c3e5f-9b2d-4f60-8a1b-2c3d4e5f6a7b");
        when(inboundEventRepository.save(any()))
                .thenAnswer(invocation -> invocation.<InboundEvent>getArgument(0).withId(ID));
        when(projectProjectionRepository.findByProjectId(projectId))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(new ProjectProjection(
                        null, projectId, 1, LifeArea.PERSONAL, "Move", "move", null, ProjectStatus.ACTIVE)));
        var input = new ManualInputDataDto("Order boxes", LifeAreaDto.PERSONAL, projectId, null);

        // when
        inboundEventDomainService.createManualInboundEvent(input);
        inboundEventDomainService.createManualInboundEvent(input);

        // then
        var captor = ArgumentCaptor.forClass(InboundEvent.class);
        verify(inboundEventRepository, times(2)).save(captor.capture());
        assertThat(captor.getAllValues()).allSatisfy(stored -> assertThat(stored.projectId()).isEqualTo(projectId));
    }

    @Test
    void thatCreatingAManualInboundEventWithAProjectOfAnotherAreaOrNotActiveShouldResultIntoAnException() {
        // given
        var projectId = UUID.fromString("7a1c3e5f-9b2d-4f60-8a1b-2c3d4e5f6a7b");
        when(projectProjectionRepository.findByProjectId(projectId))
                .thenReturn(Optional.of(new ProjectProjection(
                        null, projectId, 1, LifeArea.WORK, "Move", "move", null, ProjectStatus.ACTIVE)))
                .thenReturn(Optional.of(new ProjectProjection(
                        null, projectId, 1, LifeArea.PERSONAL, "Move", "move", null, ProjectStatus.ARCHIVED)));
        var input = new ManualInputDataDto("Order boxes", LifeAreaDto.PERSONAL, projectId, null);

        // when / then
        assertThatThrownBy(() -> inboundEventDomainService.createManualInboundEvent(input))
                .isInstanceOf(ProjectNotAllowedException.class);
        assertThatThrownBy(() -> inboundEventDomainService.createManualInboundEvent(input))
                .isInstanceOf(ProjectNotAllowedException.class);
        verify(inboundEventRepository, never()).save(any());
    }

    @Test
    void thatCreatingAMailInboundEventShouldResultIntoAStoredReceivedEventAndASignal() {
        // given
        when(inboundEventRepository.save(any()))
                .thenAnswer(invocation -> invocation.<InboundEvent>getArgument(0).withId(ID));
        var email = new EmailEventDto().id(EMAIL_ID).data(email("Invoice 4711"));

        // when
        inboundEventDomainService.createMailInboundEvent(email);

        // then
        var captor = ArgumentCaptor.forClass(InboundEvent.class);
        verify(inboundEventRepository).save(captor.capture());
        var stored = captor.getValue();
        assertThat(stored.source()).isEqualTo(EventSource.MAIL);
        assertThat(stored.sourceId()).isEqualTo(EMAIL_ID);
        assertThat(stored.area()).isEqualTo(LifeArea.WORK);
        assertThat(jsonMapper.readValue(stored.data().json(), EmailEventDataDto.class).getSubject())
                .isEqualTo("Invoice 4711");
        assertThat(stored.status()).isEqualTo(InboundEventStatus.RECEIVED);
        verify(eventPublisher).publishEvent(new InboundEventStatusChangedEvent(ID));
    }

    @Test
    void thatCreatingAKnownMailInboundEventAgainShouldResultIntoNoSecondEvent() {
        // given
        when(inboundEventRepository.existsBySourceAndSourceId(EventSource.MAIL, EMAIL_ID)).thenReturn(true);

        // when
        inboundEventDomainService.createMailInboundEvent(new EmailEventDto().id(EMAIL_ID).data(email("Again")));

        // then
        verify(inboundEventRepository, never()).save(any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void thatListingInboundEventsShouldResultIntoThePageNewestFirstWithTheElementsOfEachEvent() {
        // given
        var receivedId = UUID.fromString("9a4c2e1b-8d7f-4e3a-b2c1-0f9e8d7c6b5a");
        var taskId = UUID.fromString("6d1f0a3e-3c4b-4f63-8a3e-1e2f3a4b5c6d");
        var analyzed = new InboundEvent(ID, EventSource.MANUAL, null, LifeArea.PERSONAL, null, new EventData(jsonMapper
                        .writeValueAsString(new ManualInputDataDto("Pay the invoice", LifeAreaDto.PERSONAL, null, AndyElementTypeDto.TASK))),
                InboundEventStatus.ANALYZED, 1, NOW, NOW, 1L);
        var received = new InboundEvent(receivedId, EventSource.MAIL, EMAIL_ID, LifeArea.WORK,
                null, new EventData(jsonMapper.writeValueAsString(email("Invoice 4711"))),
                InboundEventStatus.RECEIVED, 0, NOW, NOW, 0L);
        var pageRequest = PageRequest.of(1, 2, Sort.by(Sort.Direction.DESC, "createdDate"));
        when(inboundEventRepository.findByAreaIn(Set.of(LifeArea.PERSONAL, LifeArea.WORK), pageRequest))
                .thenReturn(new PageImpl<>(List.of(received, analyzed), pageRequest, 5));
        when(outboundEventRepository.findByInboundEventIdIn(List.of(receivedId, ID))).thenReturn(List.of(
                new OutboundEvent(
                        taskId, ID, AndyElementType.TASK, LifeArea.PERSONAL, null, EventSource.MANUAL, null, null, OutboundEventStatus.PUBLISHED, NOW, NOW, 0L)));

        // when
        var list = inboundEventDomainService.listInboundEvents(List.of(), PageRequest.of(1, 2, Sort.by("text")));

        // then
        assertThat(list.totalCount()).isEqualTo(5);
        assertThat(list.totalPages()).isEqualTo(3);
        assertThat(list.items()).hasSize(2);
        var first = list.items().getFirst();
        assertThat(first.id()).isEqualTo(receivedId);
        assertThat(first.source()).isEqualTo(InboundEventSourceDto.MAIL);
        assertThat(first.area()).isEqualTo(LifeAreaDto.WORK);
        assertThat(first.subject()).isEqualTo("Invoice 4711");
        assertThat(first.from()).isEqualTo("Power company <billing@power.test>");
        assertThat(first.text()).isNull();
        assertThat(first.status()).isEqualTo(InboundEventStatusDto.RECEIVED);
        assertThat(first.elements()).isEmpty();
        var second = list.items().get(1);
        assertThat(second.id()).isEqualTo(ID);
        assertThat(second.source()).isEqualTo(InboundEventSourceDto.MANUAL);
        assertThat(second.text()).isEqualTo("Pay the invoice");
        assertThat(second.typeHint()).isEqualTo(AndyElementTypeDto.TASK);
        assertThat(second.subject()).isNull();
        assertThat(second.status()).isEqualTo(InboundEventStatusDto.ANALYZED);
        assertThat(second.elements()).containsExactly(new ElementReferenceDto(taskId, AndyElementTypeDto.TASK));
    }

    @Test
    void thatListingTheInboundEventsOfAnAreaShouldResultIntoThePageOfThisArea() {
        // given
        var work = new InboundEvent(ID, EventSource.MAIL, EMAIL_ID, LifeArea.WORK,
                null, new EventData(jsonMapper.writeValueAsString(email("Invoice 4711"))),
                InboundEventStatus.RECEIVED, 0, NOW, NOW, 0L);
        var pageRequest = PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "createdDate"));
        when(inboundEventRepository.findByAreaIn(Set.of(LifeArea.WORK), pageRequest))
                .thenReturn(new PageImpl<>(List.of(work), pageRequest, 1));

        // when
        var list = inboundEventDomainService.listInboundEvents(List.of(LifeAreaDto.WORK), PageRequest.of(0, 20));

        // then
        assertThat(list.totalCount()).isEqualTo(1);
        assertThat(list.items()).singleElement().satisfies(item -> {
            assertThat(item.id()).isEqualTo(ID);
            assertThat(item.area()).isEqualTo(LifeAreaDto.WORK);
        });
    }

    private EmailEventDataDto email(String subject) {
        return new EmailEventDataDto()
                .account("private")
                .address("andy@andy.test")
                .area(de.kirchrath.andy.core.dto.mail.LifeAreaDto.WORK)
                .from("Power company <billing@power.test>")
                .to(List.of("andy@andy.test"))
                .subject(subject)
                .receivedDate(NOW)
                .text("Please pay")
                .textTruncated(false)
                .attachments(List.of());
    }
}
