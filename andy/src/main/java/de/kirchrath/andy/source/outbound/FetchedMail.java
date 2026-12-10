package de.kirchrath.andy.source.outbound;

import java.util.List;

/**
 * @param text        header lines, names of the attachments and the text, as the analysis reads it
 * @param attachments the PDF files of the email that fit into the limit of the tenant
 */
public record FetchedMail(long uid, String from, String subject, String text, List<FetchedAttachment> attachments) {
}
