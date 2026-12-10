package de.kirchrath.andy.source.data.entity;

public enum SourceType {
    MAIL_IMAP,
    MAIL_GMAIL,
    MAIL_MICROSOFT,
    CALENDAR_CALDAV,
    CALENDAR_GOOGLE,
    CALENDAR_MICROSOFT,
    MARKDOWN_GIT;

    /** Signs in with OAuth (the member connects it at the provider) instead of a password. */
    public boolean isOAuth() {
        return this == MAIL_GMAIL || this == MAIL_MICROSOFT || this == CALENDAR_GOOGLE || this == CALENDAR_MICROSOFT;
    }

    public boolean isGoogle() {
        return this == MAIL_GMAIL || this == CALENDAR_GOOGLE;
    }

    public boolean isCalendar() {
        return this == CALENDAR_CALDAV || this == CALENDAR_GOOGLE || this == CALENDAR_MICROSOFT;
    }

    /** Is reached at an address ({@code url}) with a user name and a password or token. */
    public boolean usesUrl() {
        return this == CALENDAR_CALDAV || this == MARKDOWN_GIT;
    }

    public boolean isMail() {
        return this == MAIL_IMAP || this == MAIL_GMAIL || this == MAIL_MICROSOFT;
    }
}
