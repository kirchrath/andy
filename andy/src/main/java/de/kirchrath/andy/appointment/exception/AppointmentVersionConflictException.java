package de.kirchrath.andy.appointment.exception;

import java.util.UUID;

public class AppointmentVersionConflictException extends RuntimeException {

    public AppointmentVersionConflictException(UUID id, long expected, long actual) {
        super("Appointment " + id + " has version " + actual + ", but version " + expected + " was edited");
    }
}
