package de.kirchrath.andy.member.exception;

/** Only an owner of the tenant may do this. */
public class MemberForbiddenException extends RuntimeException {

    public MemberForbiddenException(String message) {
        super(message);
    }
}
