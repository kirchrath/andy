package de.kirchrath.andy.mail.config;

import java.util.Map;

/** The accounts and directories of {@code app.mail}, the settings of the server edition. */
public class PropertiesMailSources implements MailSources {

    private final MailProperties mailProperties;

    public PropertiesMailSources(MailProperties mailProperties) {
        this.mailProperties = mailProperties;
    }

    @Override
    public Map<String, MailProperties.Account> accounts() {
        return mailProperties.accounts();
    }

    @Override
    public Map<String, MailProperties.Directory> directories() {
        return mailProperties.directories();
    }

    @Override
    public MailProperties.Server defaults() {
        return mailProperties.defaults();
    }
}
