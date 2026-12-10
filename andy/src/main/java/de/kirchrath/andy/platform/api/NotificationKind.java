package de.kirchrath.andy.platform.api;

/** What a notification is about; the subject is the thing the member has to fix. */
public enum NotificationKind {
    /** A source could not be read any more; the subject is the source. */
    SOURCE_RECONNECT,

    /** A target refused the sign-in and was paused; the subject is the target. */
    TARGET_RECONNECT
}
