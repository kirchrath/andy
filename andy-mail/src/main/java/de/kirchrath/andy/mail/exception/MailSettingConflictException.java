package de.kirchrath.andy.mail.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** An account and a directory must not share a name, as the polling state of both is kept by name. */
@ResponseStatus(HttpStatus.CONFLICT)
public class MailSettingConflictException extends RuntimeException {

    public MailSettingConflictException(String name) {
        super("The name " + name + " is used by an account or a directory already");
    }
}
