package de.kirchrath.andy.mail.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class MailSettingNotFoundException extends RuntimeException {

    public MailSettingNotFoundException(String name) {
        super("There is no account or directory " + name);
    }
}
