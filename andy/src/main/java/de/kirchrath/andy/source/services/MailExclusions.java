package de.kirchrath.andy.source.services;

import java.util.List;
import java.util.Locale;

import de.kirchrath.andy.source.data.entity.Source;
import de.kirchrath.andy.source.outbound.FetchedMail;

/** The texts that keep a mail out of the analysis: it is skipped if its sender, its subject or its text contains one of them (case ignored). */
record MailExclusions(List<String> senders, List<String> subjects, List<String> texts) {

    static MailExclusions of(Source source) {
        return new MailExclusions(lower(source.excludedSenders()), lower(source.excludedSubjects()), lower(source.excludedTexts()));
    }

    boolean excludes(FetchedMail mail) {
        return containsAny(mail.from(), senders) || containsAny(mail.subject(), subjects) || containsAny(mail.text(), texts);
    }

    private static boolean containsAny(String value, List<String> needles) {
        if (needles.isEmpty() || value == null) {
            return false;
        }
        var lower = value.toLowerCase(Locale.ROOT);
        return needles.stream().anyMatch(lower::contains);
    }

    private static List<String> lower(List<String> values) {
        return values.stream().map(value -> value.toLowerCase(Locale.ROOT)).toList();
    }
}
