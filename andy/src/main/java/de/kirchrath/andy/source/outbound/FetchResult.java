package de.kirchrath.andy.source.outbound;

import java.util.List;

/**
 * @param uidValidity UIDVALIDITY of the mailbox
 * @param lastUid     the UID up to which the mailbox is read now; the next poll starts after it
 * @param mails       the emails read, the oldest first
 */
public record FetchResult(long uidValidity, long lastUid, List<FetchedMail> mails) {
}
