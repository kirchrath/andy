package de.kirchrath.andy.platform.api;

import java.util.UUID;

/** The PDF files of the emails of the tenant of the context, kept until the analysis of the input shows what they belong to. */
public interface InputAttachments {

    /** The largest file the tenant may store. */
    long maxSize();

    /** Keeps the file for the input; an empty or too large file and one that is already kept are ignored. */
    void add(UUID inputId, String fileName, byte[] content);
}
