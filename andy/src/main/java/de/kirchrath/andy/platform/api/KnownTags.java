package de.kirchrath.andy.platform.api;

import java.util.List;

/** The tags the tenant of the context has used for its elements; the analysis suggests them to the AI. */
public interface KnownTags {

    /** The most recently used tags, the newest first. */
    List<String> newest();
}
