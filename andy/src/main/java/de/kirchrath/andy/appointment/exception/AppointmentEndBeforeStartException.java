package de.kirchrath.andy.appointment.exception;

public class AppointmentEndBeforeStartException extends RuntimeException {

    public AppointmentEndBeforeStartException() {
        super("The end of an appointment must not be before its start");
    }
}
