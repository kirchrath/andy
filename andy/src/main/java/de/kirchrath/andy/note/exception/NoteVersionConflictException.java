package de.kirchrath.andy.note.exception;

import java.util.UUID;

public class NoteVersionConflictException extends RuntimeException {

    public NoteVersionConflictException(UUID id, long expected, long actual) {
        super("Note " + id + " has version " + actual + ", but version " + expected + " was edited");
    }
}
