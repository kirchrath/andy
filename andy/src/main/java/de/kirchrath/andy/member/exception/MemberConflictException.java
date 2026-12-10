package de.kirchrath.andy.member.exception;

/** The invited person is a member of the tenant already or invited already. */
public class MemberConflictException extends RuntimeException {

    public MemberConflictException(String message) {
        super(message);
    }
}
