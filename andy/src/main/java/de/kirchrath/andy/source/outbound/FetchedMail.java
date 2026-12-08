package de.kirchrath.andy.source.outbound;

/** @param text header lines, names of the attachments and the text, as the analysis reads it */
public record FetchedMail(long uid, String from, String subject, String text) {
}
