package de.kirchrath.andy.source.outbound;

import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Properties;
import java.util.TreeMap;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.source.config.SourceProperties;
import de.kirchrath.andy.source.exception.SourceFetchException;
import jakarta.mail.Folder;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.UIDFolder;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.search.ComparisonTerm;
import jakarta.mail.search.ReceivedDateTerm;

/** Reads the emails of an IMAP mailbox by their UIDs; always over TLS and without changing the mailbox. */
@Component
public class ImapMailClient {

    private static final String PROTOCOL = "imaps";

    private final SourceProperties properties;
    private final EmailParser emailParser;

    public ImapMailClient(SourceProperties properties, EmailParser emailParser) {
        this.properties = properties;
        this.emailParser = emailParser;
    }

    /**
     * Reads the emails after the last poll, at most {@code maxPerPoll}. Without a known UIDVALIDITY (the first poll, or the
     * mailbox was renewed) it reads the emails received since {@code since}.
     *
     * @param knownUidValidity UIDVALIDITY of the last poll, {@code null} if there was none
     * @param lastUid          the UID up to which the last poll read
     */
    public FetchResult fetch(ImapAccount account, LocalDate since, Long knownUidValidity, long lastUid) {
        try {
            var store = session(account.oauth()).getStore(PROTOCOL);
            store.connect(account.host(), account.port(), account.username(), account.password());
            try {
                return read(store.getFolder(account.mailbox()), since, knownUidValidity, lastUid);
            } finally {
                store.close();
            }
        } catch (MessagingException | IOException exception) {
            throw new SourceFetchException("Reading the mails of " + account.name() + " failed", exception);
        }
    }

    /** Signs in and opens the mailbox, to show the member whether the source works; reads nothing. */
    public void check(ImapAccount account) {
        try {
            var store = session(account.oauth()).getStore(PROTOCOL);
            store.connect(account.host(), account.port(), account.username(), account.password());
            try {
                var folder = store.getFolder(account.mailbox());
                folder.open(Folder.READ_ONLY);
                folder.close();
            } finally {
                store.close();
            }
        } catch (MessagingException exception) {
            throw new SourceFetchException("Connecting to " + account.name() + " failed", exception);
        }
    }

    private FetchResult read(Folder folder, LocalDate since, Long knownUidValidity, long lastUid)
            throws MessagingException, IOException {
        folder.open(Folder.READ_ONLY);
        try {
            var uidFolder = (UIDFolder) folder;
            var uidValidity = uidFolder.getUIDValidity();
            var highestUid = uidFolder.getUIDNext() - 1;
            var first = knownUidValidity == null || uidValidity != knownUidValidity;
            if (!first && highestUid <= lastUid) {
                return new FetchResult(uidValidity, lastUid, List.of());
            }
            var candidates = first
                    ? folder.search(new ReceivedDateTerm(ComparisonTerm.GE, startOf(since)))
                    : uidFolder.getMessagesByUID(lastUid + 1, highestUid);
            var byUid = new TreeMap<Long, Message>();
            for (var message : candidates) {
                byUid.put(uidFolder.getUID(message), message);
            }
            var mails = new ArrayList<FetchedMail>();
            for (var entry : byUid.entrySet()) {
                if (mails.size() == properties.maxPerPoll()) {
                    return new FetchResult(uidValidity, mails.getLast().uid(), List.copyOf(mails));
                }
                mails.add(emailParser.parse(entry.getKey(), (MimeMessage) entry.getValue()));
            }
            return new FetchResult(uidValidity, highestUid, List.copyOf(mails));
        } finally {
            folder.close();
        }
    }

    private static Date startOf(LocalDate day) {
        return Date.from(day.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    private Session session(boolean oauth) {
        var sessionProperties = new Properties();
        var timeout = String.valueOf(properties.timeout().toMillis());
        sessionProperties.put("mail.imaps.connectiontimeout", timeout);
        sessionProperties.put("mail.imaps.timeout", timeout);
        sessionProperties.put("mail.imaps.ssl.checkserveridentity", "true");
        sessionProperties.putAll(properties.session());
        if (oauth) {
            sessionProperties.put("mail.imaps.auth.mechanisms", "XOAUTH2");
        }
        return Session.getInstance(sessionProperties);
    }
}
