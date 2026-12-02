package de.kirchrath.andy.ask.converter;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.ask.config.AskProperties;
import de.kirchrath.andy.ask.data.entity.AskElement;
import de.kirchrath.andy.ask.data.entity.ElementKind;
import de.kirchrath.andy.ask.data.entity.LifeArea;
import de.kirchrath.andy.ask.data.query.ElementHit;
import de.kirchrath.andy.ask.dto.ElementKindDto;
import de.kirchrath.andy.ask.dto.ElementViewDto;
import de.kirchrath.andy.ask.dto.LifeAreaDto;

/** Shows the elements to the model: dates in the time zone of the user, texts shortened. */
@Component
public class ElementViewConverter {

    private static final String ELLIPSIS = "…";

    private final AskProperties askProperties;

    public ElementViewConverter(AskProperties askProperties) {
        this.askProperties = askProperties;
    }

    public ElementViewDto toView(ElementHit hit, boolean shorten, OffsetDateTime now) {
        var element = hit.element();
        var isAppointment = element.kind() == ElementKind.APPOINTMENT;
        var current = element.active() && (!isAppointment || element.endDate().isAfter(now));
        var text = element.body();
        var shortened = shorten && text != null && text.length() > askProperties.maxTextLength();
        if (shortened) {
            text = text.substring(0, askProperties.maxTextLength()) + ELLIPSIS;
        }
        return new ElementViewDto(
                element.id(),
                ElementKindDto.valueOf(element.kind().name()),
                element.title(),
                text,
                shortened ? Boolean.TRUE : null,
                element.status(),
                current,
                format(element.dueDate()),
                format(element.startDate()),
                isAppointment && !element.allDay() ? format(element.endDate()) : null,
                isAppointment ? element.allDay() : null,
                element.location(),
                element.projectId(),
                hit.projectName(),
                element.tags().isEmpty() ? null : element.tags(),
                format(element.createdDate()),
                format(element.changedDate()));
    }

    public LifeArea toArea(LifeAreaDto area) {
        return LifeArea.valueOf(area.name());
    }

    public ZoneId zone() {
        return askProperties.timeZone();
    }

    private String format(OffsetDateTime dateTime) {
        return dateTime == null ? null
                : DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(dateTime.atZoneSameInstant(askProperties.timeZone()));
    }
}
