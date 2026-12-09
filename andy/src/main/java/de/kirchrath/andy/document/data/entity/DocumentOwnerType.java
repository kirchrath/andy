package de.kirchrath.andy.document.data.entity;

/** What a document belongs to. */
public enum DocumentOwnerType {
    CONTRACT,
    INVOICE,
    /** A file of an email that waits for the analysis; it becomes a file of an invoice or contract or is removed. */
    INPUT
}
