package de.kirchrath.andy.source.outbound;

/** A PDF file of an email. */
public record FetchedAttachment(String fileName, byte[] content) {
}
