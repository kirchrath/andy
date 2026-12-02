package de.kirchrath.andy.ask.converter;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import de.kirchrath.andy.ask.data.entity.AskElement;
import de.kirchrath.andy.ask.data.entity.ElementKind;

/** What the questions need of an event of an element or a project. {@code rejected} marks a project that is gone. */
public record ElementSnapshot(AskElement element, boolean rejected) {

    public UUID id() {
        return element.id();
    }

    public ElementKind kind() {
        return element.kind();
    }

    public long version() {
        return element.elementVersion();
    }

    public List<String> tags() {
        return element.tags();
    }

    public OffsetDateTime changedDate() {
        return element.changedDate();
    }
}
