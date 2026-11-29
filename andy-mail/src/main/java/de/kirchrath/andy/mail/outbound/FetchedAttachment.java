package de.kirchrath.andy.mail.outbound;

public record FetchedAttachment(String name, String contentType, Long size) {
}
