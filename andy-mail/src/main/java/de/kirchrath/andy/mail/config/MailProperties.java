package de.kirchrath.andy.mail.config;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import de.kirchrath.andy.mail.data.entity.LifeArea;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * @param pollInterval  delay between two polls of all accounts
 * @param maxTextLength longer texts are cut to this number of characters
 * @param session       properties of the Jakarta Mail session, e.g. timeouts
 * @param defaults      server settings of accounts that do not set their own
 * @param accounts      the IMAP accounts by their name; set from the secret {@code mail_accounts_v<n>} in production
 * @param directories   directories with emails as text files by the name of their source, e.g. the Outlook plugin
 */
@Validated
@ConfigurationProperties("app.mail")
public record MailProperties(
        Duration pollInterval,
        int maxTextLength,
        Map<String, String> session,
        Server defaults,
        Map<String, @Valid Account> accounts,
        Map<String, @Valid Directory> directories) {

    public MailProperties {
        session = session == null ? Map.of() : Map.copyOf(session);
        accounts = accounts == null ? Map.of() : Map.copyOf(accounts);
        directories = directories == null ? Map.of() : Map.copyOf(directories);
        if (directories.keySet().stream().anyMatch(accounts::containsKey)) {
            throw new IllegalArgumentException("A name is used by an account and a directory");
        }
    }

    /**
     * @param path        directory with the emails as {@code *.txt} files
     * @param area        life area of all emails of this directory; required, so no email lands in an unintended area
     * @param stableAfter files changed more recently than this are still being written and are skipped
     */
    public record Directory(@NotNull Path path, @NotNull LifeArea area, Duration stableAfter) {

        public Directory {
            stableAfter = stableAfter == null ? Duration.ofSeconds(5) : stableAfter;
        }
    }

    /**
     * @param host   IMAP host, reached with TLS
     * @param port   IMAP port
     * @param folder folder whose new emails are fetched
     */
    public record Server(String host, Integer port, String folder) {
    }

    /**
     * @param username address used to sign in
     * @param password app password
     * @param host     IMAP host, the default host if empty
     * @param port     IMAP port, the default port if empty
     * @param folder   folder, the default folder if empty
     * @param area     life area of all emails of this account; required, so no email lands in an unintended area
     */
    public record Account(
            String username, String password, String host, Integer port, String folder, @NotNull LifeArea area) {
    }
}
