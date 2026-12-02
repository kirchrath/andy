package de.kirchrath.andy.core.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.repository.CrudRepository;

import de.kirchrath.andy.core.config.TestProperties;
import de.kirchrath.andy.core.converter.AlertElementConverter;
import de.kirchrath.andy.core.converter.AlertElementMapperImpl;
import de.kirchrath.andy.core.converter.AppointmentElementConverter;
import de.kirchrath.andy.core.converter.AppointmentElementMapperImpl;
import de.kirchrath.andy.core.converter.ContractElementConverter;
import de.kirchrath.andy.core.converter.ContractElementMapperImpl;
import de.kirchrath.andy.core.converter.InvoiceElementConverter;
import de.kirchrath.andy.core.converter.ShoppingItemElementConverter;
import de.kirchrath.andy.core.converter.ShoppingItemElementMapperImpl;
import de.kirchrath.andy.core.converter.InvoiceElementMapperImpl;
import de.kirchrath.andy.core.converter.NoteElementConverter;
import de.kirchrath.andy.core.converter.NoteElementMapperImpl;
import de.kirchrath.andy.core.converter.TaskElementConverter;
import de.kirchrath.andy.core.converter.TaskElementMapperImpl;
import de.kirchrath.andy.core.data.entity.CoreTag;
import de.kirchrath.andy.core.data.entity.EntityWithId;
import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.core.data.entity.AndyElementType;
import de.kirchrath.andy.core.data.entity.EventSource;
import de.kirchrath.andy.core.data.entity.OutboundEvent;
import de.kirchrath.andy.core.data.entity.OutboundEventStatus;
import de.kirchrath.andy.core.data.repository.AlertElementRepository;
import de.kirchrath.andy.core.data.repository.CoreTagRepository;
import de.kirchrath.andy.core.data.repository.AppointmentElementRepository;
import de.kirchrath.andy.core.data.repository.ContractElementRepository;
import de.kirchrath.andy.core.data.repository.InvoiceElementRepository;
import de.kirchrath.andy.core.data.repository.ShoppingItemElementRepository;
import de.kirchrath.andy.core.data.repository.NoteElementRepository;
import de.kirchrath.andy.core.data.repository.TaskElementRepository;
import de.kirchrath.andy.core.dto.AlertEventDataDto;
import de.kirchrath.andy.core.dto.AlertSeverityDto;
import de.kirchrath.andy.core.dto.AppointmentEventDataDto;
import de.kirchrath.andy.core.dto.AuditDto;
import de.kirchrath.andy.core.dto.ContractEventDataDto;
import de.kirchrath.andy.core.dto.ElementEventDto;
import de.kirchrath.andy.core.dto.InvoiceEventDataDto;
import de.kirchrath.andy.core.dto.ShoppingItemEventDataDto;
import de.kirchrath.andy.core.dto.NoteEventDataDto;
import de.kirchrath.andy.core.dto.QualificationResultDto;
import de.kirchrath.andy.core.dto.TaskEventDataDto;
import de.kirchrath.andy.core.dto.TaskPriorityDto;
import de.kirchrath.andy.core.outbound.ElementEventPublisher;
import de.kirchrath.andy.core.outbound.ElementQualificationClient;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

class ElementProcessorTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-11-24T10:00:00+01:00");
    private static final UUID OUTBOUND_EVENT_ID = UUID.fromString("6d1f0a3e-3c4b-4f63-8a3e-1e2f3a4b5c6d");
    private static final OutboundEvent OUTBOUND_EVENT = new OutboundEvent(
            OUTBOUND_EVENT_ID, UUID.fromString("3f2b9c1d-7e6a-4b5c-9d8e-1a2b3c4d5e6f"), AndyElementType.TASK,
            LifeArea.PERSONAL,
            null, EventSource.MANUAL, null, null, OutboundEventStatus.PUBLISHED, NOW, NOW, 0L);
    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    private static final CoreTagRepository CORE_TAG_REPOSITORY = mock(CoreTagRepository.class);
    private static final ElementTags ELEMENT_TAGS = new ElementTags(CORE_TAG_REPOSITORY);

    private final ElementQualificationClient elementQualificationClient = mock(ElementQualificationClient.class);
    private final ElementEventPublisher elementEventPublisher = mock(ElementEventPublisher.class);

    record Case<D>(
            AndyElementType type,
            String topic,
            String prompt,
            D validData,
            D invalidData,
            Function<Fixture, ElementProcessor<D, ?, ?>> factory) {

        @Override
        public String toString() {
            return type.name();
        }
    }

    record Fixture(
            ElementQualificationClient client, ElementEventPublisher publisher, CrudRepository<?, UUID> repository) {
    }

    static Stream<Case<?>> cases() {
        return Stream.of(
                new Case<>(AndyElementType.TASK, "andy_core_task", "prompts/qualification/task.st",
                        new TaskEventDataDto("Pay bill", "Electricity", NOW, TaskPriorityDto.HIGH, List.of("tax")),
                        new TaskEventDataDto(" ", null, null, null, null),
                        fixture -> new TaskElementProcessor(TestProperties.topics(), TestProperties.prompts(),
                                fixture.client(), fixture.publisher(), VALIDATOR, ELEMENT_TAGS, (TaskElementRepository) fixture.repository(),
                                new TaskElementConverter(new TaskElementMapperImpl()))),
                new Case<>(AndyElementType.ALERT, "andy_core_alert", "prompts/qualification/alert.st",
                        new AlertEventDataDto("Mail bounced", "Mailbox full", AlertSeverityDto.WARNING, "Mailserver", List.of("mail")),
                        new AlertEventDataDto("Mail bounced", null, null, null, null),
                        fixture -> new AlertElementProcessor(TestProperties.topics(), TestProperties.prompts(),
                                fixture.client(), fixture.publisher(), VALIDATOR, ELEMENT_TAGS, (AlertElementRepository) fixture.repository(),
                                new AlertElementConverter(new AlertElementMapperImpl()))),
                new Case<>(AndyElementType.APPOINTMENT, "andy_core_appointment", "prompts/qualification/appointment.st",
                        new AppointmentEventDataDto("Dentist", NOW, NOW.plusHours(1), false, "Main street", null, List.of("health")),
                        new AppointmentEventDataDto("Dentist", null, null, null, null, null, null),
                        fixture -> new AppointmentElementProcessor(TestProperties.topics(), TestProperties.prompts(),
                                fixture.client(), fixture.publisher(), VALIDATOR, ELEMENT_TAGS, (AppointmentElementRepository) fixture.repository(),
                                new AppointmentElementConverter(new AppointmentElementMapperImpl()))),
                new Case<>(AndyElementType.INVOICE, "andy_core_invoice", "prompts/qualification/invoice.st",
                        new InvoiceEventDataDto("Power Ltd", "R-1", new BigDecimal("42.50"), "EUR", NOW, null, List.of()),
                        new InvoiceEventDataDto("Power Ltd", null, null, null, null, null, List.of()),
                        fixture -> new InvoiceElementProcessor(TestProperties.topics(), TestProperties.prompts(),
                                fixture.client(), fixture.publisher(), VALIDATOR, ELEMENT_TAGS, (InvoiceElementRepository) fixture.repository(),
                                new InvoiceElementConverter(new InvoiceElementMapperImpl()))),
                new Case<>(AndyElementType.CONTRACT, "andy_core_contract", "prompts/qualification/contract.st",
                        new ContractEventDataDto("Power Ltd", "Electricity", NOW, null, NOW.plusMonths(1), null, List.of()),
                        new ContractEventDataDto(null, "Electricity", null, null, null, null, List.of()),
                        fixture -> new ContractElementProcessor(TestProperties.topics(), TestProperties.prompts(),
                                fixture.client(), fixture.publisher(), VALIDATOR, ELEMENT_TAGS, (ContractElementRepository) fixture.repository(),
                                new ContractElementConverter(new ContractElementMapperImpl()))),
                new Case<>(AndyElementType.SHOPPING_ITEM, "andy_core_shopping_item", "prompts/qualification/shopping-item.st",
                        new ShoppingItemEventDataDto("Milk", new BigDecimal("2"), "l", "Dairy", "organic"),
                        new ShoppingItemEventDataDto(" ", null, null, null, null),
                        fixture -> new ShoppingItemElementProcessor(TestProperties.topics(), TestProperties.prompts(),
                                fixture.client(), fixture.publisher(), VALIDATOR, ELEMENT_TAGS, (ShoppingItemElementRepository) fixture.repository(),
                                new ShoppingItemElementConverter(new ShoppingItemElementMapperImpl()))),
                new Case<>(AndyElementType.NOTE, "andy_core_note", "prompts/qualification/note.st",
                        new NoteEventDataDto("Minutes", "Budget approved", List.of("budget")),
                        new NoteEventDataDto("Minutes", "", null),
                        fixture -> new NoteElementProcessor(TestProperties.topics(), TestProperties.prompts(),
                                fixture.client(), fixture.publisher(), VALIDATOR, ELEMENT_TAGS, (NoteElementRepository) fixture.repository(),
                                new NoteElementConverter(new NoteElementMapperImpl()))));
    }

    @ParameterizedTest
    @MethodSource("cases")
    <D> void thatQualifyingValidDataShouldResultIntoTheData(Case<D> testCase) {
        // given
        var processor = processor(testCase, mock(repositoryType(testCase.type())));
        when(elementQualificationClient.<D>qualify(eq(LifeArea.WORK), any(), eq("Some input"), eq(NOW), any(), any()))
                .thenReturn(new QualificationResultDto<>(List.of(testCase.validData(), testCase.validData())));

        // when
        var data = processor.qualify(LifeArea.WORK, "Some input", NOW);

        // then
        assertThat(data).containsExactly(testCase.validData(), testCase.validData());
        assertThat(processor.type()).isEqualTo(testCase.type());
        verify(elementQualificationClient).qualify(eq(LifeArea.WORK), eq(new ClassPathResource(testCase.prompt())), eq("Some input"),
                eq(NOW), any(), any());
    }

    @ParameterizedTest
    @MethodSource("cases")
    <D> void thatQualifyingDataWithoutRequiredFieldsShouldResultIntoAConstraintViolation(Case<D> testCase) {
        // given
        var processor = processor(testCase, mock(repositoryType(testCase.type())));
        when(elementQualificationClient.<D>qualify(any(), any(), any(), any(), any(), any()))
                .thenReturn(new QualificationResultDto<>(List.of(testCase.validData(), testCase.invalidData())));

        // when / then
        assertThatThrownBy(() -> processor.qualify(LifeArea.WORK, "Some input", NOW)).isInstanceOf(ConstraintViolationException.class);
    }

    @ParameterizedTest
    @MethodSource("cases")
    <D> void thatQualifyingWithoutResultShouldResultIntoNoItems(Case<D> testCase) {
        // given
        var processor = processor(testCase, mock(repositoryType(testCase.type())));

        // when / then
        assertThat(processor.qualify(LifeArea.WORK, "Some input", NOW)).isEmpty();
    }

    @ParameterizedTest
    @MethodSource("cases")
    <D> void thatQualifyingWithoutItemsShouldResultIntoNoItems(Case<D> testCase) {
        // given
        var processor = processor(testCase, mock(repositoryType(testCase.type())));
        when(elementQualificationClient.<D>qualify(any(), any(), any(), any(), any(), any()))
                .thenReturn(new QualificationResultDto<>(null));

        // when / then
        assertThat(processor.qualify(LifeArea.WORK, "Some input", NOW)).isEmpty();
    }

    @ParameterizedTest
    @MethodSource("cases")
    <D> void thatQualifyingWithAnEmptyItemListShouldResultIntoNoItems(Case<D> testCase) {
        // given
        var processor = processor(testCase, mock(repositoryType(testCase.type())));
        when(elementQualificationClient.<D>qualify(any(), any(), any(), any(), any(), any()))
                .thenReturn(new QualificationResultDto<>(List.of()));

        // when / then
        assertThat(processor.qualify(LifeArea.WORK, "Some input", NOW)).isEmpty();
    }

    @ParameterizedTest
    @MethodSource("cases")
    @SuppressWarnings({"unchecked", "rawtypes"})
    <D> void thatStoringAndPublishingShouldResultIntoAStoredElementAndAnEventOnTheTopic(Case<D> testCase) {
        // given
        CrudRepository repository = mock(repositoryType(testCase.type()));
        when(repository.save(any())).thenAnswer(invocation -> ((EntityWithId<?>) invocation.getArgument(0))
                .withId(UUID.fromString("0b8f3a52-5a0e-4d7f-9f43-2f1c7f0f4a11")));
        var processor = processor(testCase, repository);

        // when
        processor.storeAndPublish(OUTBOUND_EVENT, testCase.validData());

        // then
        var captor = ArgumentCaptor.forClass(ElementEventDto.class);
        verify(elementEventPublisher).publish(eq(testCase.topic()), captor.capture());
        var event = (Record) captor.getValue();
        assertThat(event).hasFieldOrPropertyWithValue("id", OUTBOUND_EVENT_ID)
                .hasFieldOrPropertyWithValue("audit", new AuditDto(NOW, NOW, 0L))
                .hasFieldOrPropertyWithValue("data", testCase.validData());
    }

    @Test
    void thatQualifyingTagsShouldResultIntoNormalizedTagsAndTheKnownTagsOfTheAreaForTheModel() {
        // given
        var repository = mock(CoreTagRepository.class);
        when(repository.findByAreaOrderByCreatedDateDesc(any(), any())).thenReturn(
                List.of(new CoreTag(null, LifeArea.WORK, "tax", null, null, null)));
        var processor = new TaskElementProcessor(TestProperties.topics(), TestProperties.prompts(),
                elementQualificationClient, elementEventPublisher, VALIDATOR, new ElementTags(repository),
                mock(TaskElementRepository.class), new TaskElementConverter(new TaskElementMapperImpl()));
        when(elementQualificationClient.<TaskEventDataDto>qualify(any(), any(), any(), any(), any(), any()))
                .thenReturn(new QualificationResultDto<>(List.of(
                        new TaskEventDataDto("Pay bill", null, null, TaskPriorityDto.NORMAL, List.of(" #Tax ", "TAX", "Home")))));

        // when
        var data = processor.qualify(LifeArea.WORK, "Some input", NOW);

        // then
        assertThat(data).singleElement().satisfies(item -> assertThat(item.tags()).containsExactly("tax", "home"));
        verify(elementQualificationClient).qualify(eq(LifeArea.WORK), any(), eq("Some input"), eq(NOW),
                eq(List.of("tax")), any());
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void thatStoringAnElementShouldTeachItsTagsToTheCatalogOfTheArea() {
        // given
        var repository = mock(CoreTagRepository.class);
        var elementRepository = mock(TaskElementRepository.class);
        when(elementRepository.save(any())).thenAnswer(invocation -> ((EntityWithId<?>) invocation.getArgument(0))
                .withId(UUID.fromString("0b8f3a52-5a0e-4d7f-9f43-2f1c7f0f4a11")));
        var processor = new TaskElementProcessor(TestProperties.topics(), TestProperties.prompts(),
                elementQualificationClient, elementEventPublisher, VALIDATOR, new ElementTags(repository),
                elementRepository, new TaskElementConverter(new TaskElementMapperImpl()));

        // when
        processor.storeAndPublish(OUTBOUND_EVENT, new TaskEventDataDto("Pay bill", null, null, TaskPriorityDto.NORMAL,
                List.of("tax")));

        // then
        var saved = ArgumentCaptor.forClass(CoreTag.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().area()).isEqualTo(LifeArea.PERSONAL);
        assertThat(saved.getValue().name()).isEqualTo("tax");
    }

    private <D> ElementProcessor<D, ?, ?> processor(Case<D> testCase, CrudRepository<?, UUID> repository) {
        return testCase.factory().apply(new Fixture(elementQualificationClient, elementEventPublisher, repository));
    }

    private static Class<? extends CrudRepository> repositoryType(AndyElementType type) {
        return switch (type) {
            case TASK -> TaskElementRepository.class;
            case ALERT -> AlertElementRepository.class;
            case APPOINTMENT -> AppointmentElementRepository.class;
            case INVOICE -> InvoiceElementRepository.class;
            case CONTRACT -> ContractElementRepository.class;
            case SHOPPING_ITEM -> ShoppingItemElementRepository.class;
            case NOTE -> NoteElementRepository.class;
        };
    }
}
