package de.kirchrath.andy.document.exception;

public class DocumentTooLargeException extends RuntimeException {

    public DocumentTooLargeException(long size, long max) {
        super("The file has " + size + " bytes, but at most " + max + " are allowed");
    }
}
