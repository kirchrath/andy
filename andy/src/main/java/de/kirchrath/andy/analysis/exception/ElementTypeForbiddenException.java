package de.kirchrath.andy.analysis.exception;

/** Only an owner of the tenant may see and change the element types. */
public class ElementTypeForbiddenException extends RuntimeException {

    public ElementTypeForbiddenException() {
        super("Only an owner may see and change the element types");
    }
}
