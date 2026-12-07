package de.kirchrath.andy.project.exception;

public class ProjectNameConflictException extends RuntimeException {

    public ProjectNameConflictException(String name) {
        super("A project named " + name + " exists already");
    }
}
