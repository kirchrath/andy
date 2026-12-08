package de.kirchrath.andy.target.data.entity;

/** What a target is: a CalDAV calendar, or the calendar or the task list of a Google account. */
public enum TargetType {
    CALDAV,
    GOOGLE_CALENDAR,
    GOOGLE_TASKS;

    public boolean isGoogle() {
        return this != CALDAV;
    }

    /** The kind of elements a target of this type can receive; a CalDAV calendar takes any. */
    public boolean accepts(TargetKind kind) {
        return switch (this) {
            case CALDAV -> true;
            case GOOGLE_CALENDAR -> kind == TargetKind.APPOINTMENT;
            case GOOGLE_TASKS -> kind == TargetKind.TASK;
        };
    }
}
