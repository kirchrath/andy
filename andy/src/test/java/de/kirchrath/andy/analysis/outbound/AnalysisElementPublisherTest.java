package de.kirchrath.andy.analysis.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import de.kirchrath.andy.analysis.api.AnalysisAppointmentEventDto;
import de.kirchrath.andy.analysis.api.AnalysisNoteEventDto;
import de.kirchrath.andy.analysis.api.AnalysisProjectEventDto;
import de.kirchrath.andy.analysis.dto.ProjectSuggestionDto;
import de.kirchrath.andy.analysis.api.AnalysisTaskEventDto;
import de.kirchrath.andy.analysis.api.AnalysisTaskPriorityDto;
import de.kirchrath.andy.analysis.config.AnalysisTopicProperties;
import de.kirchrath.andy.analysis.dto.ExtractedAppointmentDto;
import de.kirchrath.andy.analysis.api.AnalysisShoppingActionDto;
import de.kirchrath.andy.analysis.api.AnalysisShoppingEventDto;
import de.kirchrath.andy.analysis.api.AnalysisContractEventDto;
import de.kirchrath.andy.analysis.dto.ExtractedContractDto;
import de.kirchrath.andy.analysis.api.AnalysisContractIntervalDto;
import de.kirchrath.andy.analysis.api.AnalysisNoticeUnitDto;
import de.kirchrath.andy.analysis.api.AnalysisInvoiceEventDto;
import de.kirchrath.andy.analysis.dto.ExtractedInvoiceDto;
import de.kirchrath.andy.analysis.dto.ExtractedNoteDto;
import de.kirchrath.andy.analysis.dto.ExtractedShoppingDto;
import de.kirchrath.andy.analysis.dto.ExtractedTaskDto;
import de.kirchrath.andy.platform.api.EventPublisher;

class AnalysisElementPublisherTest {

    private final EventPublisher eventPublisher = mock(EventPublisher.class);
    private final AnalysisElementPublisher publisher = new AnalysisElementPublisher(eventPublisher,
            new AnalysisTopicProperties("job", "task", "appointment", "note", "shopping", "contract", "invoice", "project"));

    @Test
    void thatTheSamePositionOfTheSameInputShouldResultIntoTheSameTaskIdAndOtherPositionsIntoOtherOnes() {
        // given
        var inputId = UUID.randomUUID();
        var task = new ExtractedTaskDto(" Buy milk ", "2 l", null, AnalysisTaskPriorityDto.HIGH, null);

        // when
        var projectId = UUID.randomUUID();
        publisher.publishTask(inputId, projectId, null, "user", 0, task);
        publisher.publishTask(inputId, projectId, null, "user", 0, task);
        publisher.publishTask(inputId, projectId, null, "user", 1, task);

        // then
        var events = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, org.mockito.Mockito.times(3)).publish(eq("task"), org.mockito.ArgumentMatchers.any(UUID.class),
                events.capture());
        var published = events.getAllValues().stream().map(AnalysisTaskEventDto.class::cast).toList();
        assertThat(published.get(0).id()).isEqualTo(published.get(1).id()).isNotEqualTo(published.get(2).id());
        assertThat(published.get(0)).extracting(AnalysisTaskEventDto::inputId, AnalysisTaskEventDto::title,
                AnalysisTaskEventDto::description, AnalysisTaskEventDto::priority, AnalysisTaskEventDto::projectId)
                .containsExactly(inputId, "Buy milk", "2 l", AnalysisTaskPriorityDto.HIGH, projectId);
    }

    @Test
    void thatAnAppointmentShouldResultIntoItsOwnIdThatDiffersFromTheTaskIdOfTheSamePosition() {
        // given
        var inputId = UUID.randomUUID();
        var start = OffsetDateTime.parse("2026-12-08T10:00:00Z");
        var appointment = new ExtractedAppointmentDto(" Dentist ", start, null, false, "Main street", null,
                java.util.List.of("Health", "#health", "care"));

        // when
        publisher.publishAppointment(inputId, null, null, "user", 0, appointment);
        publisher.publishTask(inputId, null, null, "user", 0, new ExtractedTaskDto("Task", null, null, AnalysisTaskPriorityDto.LOW, null));

        // then
        var events = ArgumentCaptor.forClass(Object.class);
        var ids = ArgumentCaptor.forClass(UUID.class);
        verify(eventPublisher).publish(eq("appointment"), ids.capture(), events.capture());
        var published = (AnalysisAppointmentEventDto) events.getValue();
        assertThat(published).extracting(AnalysisAppointmentEventDto::id, AnalysisAppointmentEventDto::inputId,
                AnalysisAppointmentEventDto::title, AnalysisAppointmentEventDto::start,
                AnalysisAppointmentEventDto::location, AnalysisAppointmentEventDto::tags)
                .containsExactly(ids.getValue(), inputId, "Dentist", start, "Main street",
                        java.util.List.of("health", "care"));
        verify(eventPublisher).publish(eq("task"), org.mockito.ArgumentMatchers.argThat(id -> !id.equals(ids.getValue())),
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void thatAShoppingInstructionShouldResultIntoAStableIdAndAtLeastQuantityOne() {
        // given
        var inputId = UUID.randomUUID();

        // when
        publisher.publishShopping(inputId, "user", 0, new ExtractedShoppingDto(" Milk ", null, AnalysisShoppingActionDto.ADD));
        publisher.publishShopping(inputId, "user", 0, new ExtractedShoppingDto("Milk", 0, AnalysisShoppingActionDto.ADD));
        publisher.publishShopping(inputId, "user", 1, new ExtractedShoppingDto("Bread", 3, AnalysisShoppingActionDto.CHECK));

        // then
        var events = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, org.mockito.Mockito.times(3)).publish(eq("shopping"), org.mockito.ArgumentMatchers.any(UUID.class),
                events.capture());
        var published = events.getAllValues().stream().map(AnalysisShoppingEventDto.class::cast).toList();
        assertThat(published.get(0).id()).isEqualTo(published.get(1).id()).isNotEqualTo(published.get(2).id());
        assertThat(published.get(0)).extracting(AnalysisShoppingEventDto::text, AnalysisShoppingEventDto::quantity,
                AnalysisShoppingEventDto::triggeredBy, AnalysisShoppingEventDto::inputId).containsExactly("Milk", 1, "user", inputId);
        assertThat(published.get(1).quantity()).isEqualTo(1);
        assertThat(published.get(2)).extracting(AnalysisShoppingEventDto::quantity, AnalysisShoppingEventDto::action)
                .containsExactly(3, AnalysisShoppingActionDto.CHECK);
    }

    @Test
    void thatAContractShouldKeepPlausibleValuesOnlyAndResultIntoAStableId() {
        // given
        var inputId = UUID.randomUUID();
        var good = new ExtractedContractDto(" Telekom ", " Internet ", " 123 ", java.time.LocalDate.of(2026, 1, 1), 24, 3,
                AnalysisNoticeUnitDto.MONTHS, new java.math.BigDecimal("29.99"), "EUR", AnalysisContractIntervalDto.MONTHLY);
        var bad = new ExtractedContractDto(" ", "Gym", " ", null, 0, 1000, null, new java.math.BigDecimal("-1"), "euro",
                AnalysisContractIntervalDto.YEARLY);
        var half = new ExtractedContractDto(null, "Phone", null, null, 601, -1, AnalysisNoticeUnitDto.DAYS,
                new java.math.BigDecimal("1000000000000"), "EUR", null);
        var noCurrency = new ExtractedContractDto(null, "Power", null, null, null, 2, null, new java.math.BigDecimal("5"), null,
                AnalysisContractIntervalDto.QUARTERLY);
        var badCurrency = new ExtractedContractDto(null, "Water", null, null, null, null, null, new java.math.BigDecimal("5"), "euro",
                null);

        // when
        publisher.publishContract(inputId, "user", 0, good);
        publisher.publishContract(inputId, "user", 0, good);
        publisher.publishContract(inputId, "user", 1, bad);
        publisher.publishContract(inputId, "user", 2, half);
        publisher.publishContract(inputId, "user", 3, noCurrency);
        publisher.publishContract(inputId, "user", 4, badCurrency);
        publisher.publishContract(inputId, "user", 5, new ExtractedContractDto(null, "Plain", null, null, null, null, null, null, null, null));

        // then
        var events = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, org.mockito.Mockito.times(7)).publish(eq("contract"), org.mockito.ArgumentMatchers.any(UUID.class),
                events.capture());
        var published = events.getAllValues().stream().map(AnalysisContractEventDto.class::cast).toList();
        assertThat(published.get(0).id()).isEqualTo(published.get(1).id()).isNotEqualTo(published.get(2).id());
        assertThat(published.get(0)).extracting(AnalysisContractEventDto::provider, AnalysisContractEventDto::title,
                AnalysisContractEventDto::contractNumber, AnalysisContractEventDto::durationMonths,
                AnalysisContractEventDto::noticeAmount, AnalysisContractEventDto::noticeUnit, AnalysisContractEventDto::costCurrency,
                AnalysisContractEventDto::costInterval, AnalysisContractEventDto::triggeredBy, AnalysisContractEventDto::inputId)
                .containsExactly("Telekom", "Internet", "123", 24, 3, AnalysisNoticeUnitDto.MONTHS, "EUR", AnalysisContractIntervalDto.MONTHLY, "user",
                        inputId);
        assertThat(published.get(2)).extracting(AnalysisContractEventDto::provider, AnalysisContractEventDto::contractNumber,
                AnalysisContractEventDto::durationMonths, AnalysisContractEventDto::noticeAmount,
                AnalysisContractEventDto::noticeUnit, AnalysisContractEventDto::costAmount, AnalysisContractEventDto::costCurrency,
                AnalysisContractEventDto::costInterval).containsOnlyNulls();
        assertThat(published.get(3)).extracting(AnalysisContractEventDto::durationMonths, AnalysisContractEventDto::noticeAmount,
                AnalysisContractEventDto::noticeUnit, AnalysisContractEventDto::costAmount).containsOnlyNulls();
        assertThat(published.get(4)).extracting(AnalysisContractEventDto::noticeAmount, AnalysisContractEventDto::costCurrency,
                AnalysisContractEventDto::costInterval).containsExactly(null, null, AnalysisContractIntervalDto.QUARTERLY);
        assertThat(published.get(5).costCurrency()).isNull();
    }

    @Test
    void thatAnInvoiceShouldKeepPlausibleValuesOnlyAndResultIntoAStableId() {
        // given
        var inputId = UUID.randomUUID();
        var good = new ExtractedInvoiceDto(" Telekom ", " R-1 ", new java.math.BigDecimal("59.90"), "EUR", java.time.LocalDate.of(2026, 1, 1),
                java.time.LocalDate.of(2026, 1, 15));
        var bad = new ExtractedInvoiceDto("Gym", " ", new java.math.BigDecimal("-1"), "EUR", null, null);
        var badCurrency = new ExtractedInvoiceDto("Water", null, new java.math.BigDecimal("5"), "euro", null, null);
        var none = new ExtractedInvoiceDto("Power", null, null, "EUR", null, null);

        // when
        publisher.publishInvoice(inputId, "user", 0, good);
        publisher.publishInvoice(inputId, "user", 0, good);
        publisher.publishInvoice(inputId, "user", 1, bad);
        publisher.publishInvoice(inputId, "user", 2, badCurrency);
        publisher.publishInvoice(inputId, "user", 3, none);

        // then
        var events = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, org.mockito.Mockito.times(5)).publish(eq("invoice"), org.mockito.ArgumentMatchers.any(UUID.class),
                events.capture());
        var published = events.getAllValues().stream().map(AnalysisInvoiceEventDto.class::cast).toList();
        assertThat(published.get(0).id()).isEqualTo(published.get(1).id()).isNotEqualTo(published.get(2).id());
        assertThat(published.get(0)).extracting(AnalysisInvoiceEventDto::sender, AnalysisInvoiceEventDto::invoiceNumber,
                AnalysisInvoiceEventDto::currency, AnalysisInvoiceEventDto::triggeredBy, AnalysisInvoiceEventDto::inputId,
                AnalysisInvoiceEventDto::dueDate)
                .containsExactly("Telekom", "R-1", "EUR", "user", inputId, java.time.LocalDate.of(2026, 1, 15));
        assertThat(published.get(2)).extracting(AnalysisInvoiceEventDto::invoiceNumber, AnalysisInvoiceEventDto::amount,
                AnalysisInvoiceEventDto::currency).containsOnlyNulls();
        assertThat(published.get(3).currency()).isNull();
        assertThat(published.get(4).currency()).isNull();
    }

    @Test
    void thatAProjectShouldResultIntoTheSameIdForTheSameInputAndTheStrippedTexts() {
        // given
        var inputId = UUID.randomUUID();

        // when
        var first = publisher.publishProject(inputId, new ProjectSuggestionDto(" Moving ", " New flat "));
        var second = publisher.publishProject(inputId, new ProjectSuggestionDto("Moving", " "));
        publisher.publishProject(inputId, new ProjectSuggestionDto("Moving", null));

        // then
        assertThat(first).isEqualTo(second).isNotEqualTo(inputId);
        var events = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, org.mockito.Mockito.times(3)).publish(eq("project"), eq(first), events.capture());
        assertThat(events.getAllValues().get(0)).isEqualTo(new AnalysisProjectEventDto(first, inputId, "Moving", "New flat"));
        assertThat(events.getAllValues().get(1)).isEqualTo(new AnalysisProjectEventDto(first, inputId, "Moving", null));
        assertThat(events.getAllValues().get(2)).isEqualTo(events.getAllValues().get(1));
    }

    @Test
    void thatANoteShouldResultIntoItsOwnIdAndTheStrippedTexts() {
        // given
        var inputId = UUID.randomUUID();

        // when
        publisher.publishNote(inputId, null, null, "user", 0, new ExtractedNoteDto(" Trip ", " Ideas ", java.util.List.of("Travel", "travel")));
        publisher.publishNote(inputId, null, null, "user", 1, new ExtractedNoteDto("Other", "Text", null));

        // then
        var events = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, org.mockito.Mockito.times(2)).publish(eq("note"), org.mockito.ArgumentMatchers.any(UUID.class),
                events.capture());
        var first = (AnalysisNoteEventDto) events.getAllValues().get(0);
        var second = (AnalysisNoteEventDto) events.getAllValues().get(1);
        assertThat(first.id()).isNotEqualTo(second.id());
        assertThat(first).extracting(AnalysisNoteEventDto::inputId, AnalysisNoteEventDto::title,
                AnalysisNoteEventDto::summary, AnalysisNoteEventDto::tags)
                .containsExactly(inputId, "Trip", "Ideas", java.util.List.of("travel"));
    }
}
