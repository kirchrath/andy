package de.kirchrath.andy.platform.api;

import java.util.UUID;
import java.util.List;

/** Asks the project module of the tenant of the context; implemented there, used by the modules whose elements have a project. */
public interface ProjectLookup {

    /** Whether the project exists and is active, i.e. may be set on an element. */
    boolean isActive(UUID id);

    /** The projects the AI may choose from: the active and the proposed ones, by name. */
    List<ProjectOptionDto> options();
}
