package de.kirchrath.andy.core.outbound;

import de.kirchrath.andy.platform.ai.AreaChatClients;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.core.config.PromptProperties;
import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.core.data.entity.ProjectProjection;
import de.kirchrath.andy.core.dto.ProjectDecisionDto;

@Component
public class ProjectDecisionClient {

    private static final String LINE_BREAK = "\n";
    private static final String NO_PROJECTS = "(none yet)";

    private final AreaChatClients areaChatClients;
    private final PromptProperties promptProperties;

    public ProjectDecisionClient(AreaChatClients areaChatClients, PromptProperties promptProperties) {
        this.areaChatClients = areaChatClients;
        this.promptProperties = promptProperties;
    }

    /**
     * Asks the provider of the life area, so that the names of its projects never leave the provider chosen for it.
     */
    public ProjectDecisionDto decide(LifeArea area, String text, List<ProjectProjection> projects) {
        return areaChatClients.of(area.name()).prompt()
                .user(user -> user.text(promptProperties.project())
                        .param("text", text)
                        .param("projects", describe(projects)))
                .call()
                .entity(ProjectDecisionDto.class);
    }

    private String describe(List<ProjectProjection> projects) {
        if (projects.isEmpty()) {
            return NO_PROJECTS;
        }
        return projects.stream()
                .map(project -> "- id " + project.projectId() + ": " + project.name()
                        + (project.description() == null ? "" : " (" + project.description() + ")"))
                .collect(Collectors.joining(LINE_BREAK));
    }
}
