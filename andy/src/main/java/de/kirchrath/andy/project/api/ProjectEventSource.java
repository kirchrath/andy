package de.kirchrath.andy.project.api;

import java.util.List;

/** Reads the projects of the tenant of the context as events; implemented in the project module, used to build the graph anew. */
public interface ProjectEventSource {

    List<ProjectEventDto> events();
}
