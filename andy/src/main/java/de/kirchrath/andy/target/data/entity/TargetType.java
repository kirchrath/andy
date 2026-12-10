package de.kirchrath.andy.target.data.entity;

/** What a target is: a CalDAV calendar, the calendar or the task list of a Google account, or a Git repository of Markdown notes. */
public enum TargetType {
    CALDAV,
    GOOGLE_CALENDAR,
    GOOGLE_TASKS,
    MARKDOWN_GIT;

    public boolean isGoogle() {
        return this == GOOGLE_CALENDAR || this == GOOGLE_TASKS;
    }

    /** Whether the target has an address, a user name and a password of its own (not connected at a provider). */
    public boolean usesCredentials() {
        return !isGoogle();
    }

    /** The kind of elements a target of this type can receive. */
    public boolean accepts(TargetKind kind) {
        return switch (this) {
            case CALDAV -> kind != TargetKind.NOTE;
            case MARKDOWN_GIT -> kind == TargetKind.NOTE;
            case GOOGLE_CALENDAR -> kind == TargetKind.APPOINTMENT;
            case GOOGLE_TASKS -> kind == TargetKind.TASK || kind == TargetKind.SHOPPING;
        };
    }
}
