package de.kirchrath.andy.task.api;

import java.util.List;

/** Reads the tasks of the tenant of the context as events; implemented in the task module, used to build the graph anew. */
public interface TaskEventSource {

    List<TaskEventDto> events();
}
