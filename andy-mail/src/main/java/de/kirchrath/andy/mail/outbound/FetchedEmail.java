package de.kirchrath.andy.mail.outbound;

import java.time.OffsetDateTime;
import java.util.List;

public record FetchedEmail(
        long uid,
        String messageId,
        String sender,
        List<String> recipients,
        String subject,
        OffsetDateTime sentDate,
        OffsetDateTime receivedDate,
        String text,
        boolean textTruncated,
        List<FetchedAttachment> attachments) {

    public FetchedEmail withUid(long newUid) {
        return new FetchedEmail(newUid, messageId, sender, recipients, subject, sentDate, receivedDate, text,
                textTruncated, attachments);
    }
}
