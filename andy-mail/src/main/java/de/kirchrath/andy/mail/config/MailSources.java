package de.kirchrath.andy.mail.config;

import java.util.Map;

/**
 * Where the IMAP accounts and the directories with emails come from. The server edition reads them from the configuration
 * ({@link PropertiesMailSources}); the local edition lets the user manage them in the application.
 */
public interface MailSources {

    /** The IMAP accounts by their name. */
    Map<String, MailProperties.Account> accounts();

    /** The directories with emails by the name of their source. */
    Map<String, MailProperties.Directory> directories();

    /** The server settings of accounts that do not set their own. */
    MailProperties.Server defaults();
}
