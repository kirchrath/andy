package de.kirchrath.andy.source.data.entity;

public enum SourceType {
    MAIL_IMAP,
    MAIL_GMAIL,
    MAIL_MICROSOFT,
    CALENDAR_CALDAV;

    /** Signs in with OAuth (the member connects it at the provider) instead of a password. */
    public boolean isOAuth() {
        return this == MAIL_GMAIL || this == MAIL_MICROSOFT;
    }
}
