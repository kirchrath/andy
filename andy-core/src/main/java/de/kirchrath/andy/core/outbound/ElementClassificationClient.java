package de.kirchrath.andy.core.outbound;

import de.kirchrath.andy.platform.ai.AreaChatClients;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.core.config.PromptProperties;
import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.core.dto.ClassificationResultDto;
import de.kirchrath.andy.core.dto.AndyElementTypeDto;

@Component
public class ElementClassificationClient {

    private final AreaChatClients areaChatClients;
    private final PromptProperties promptProperties;

    public ElementClassificationClient(AreaChatClients areaChatClients, PromptProperties promptProperties) {
        this.areaChatClients = areaChatClients;
        this.promptProperties = promptProperties;
    }

    /** Asks the provider of the life area, so that an input never leaves the provider chosen for its area. */
    public ClassificationResultDto classify(LifeArea area, String text, AndyElementTypeDto typeHint) {
        return areaChatClients.of(area.name()).prompt()
                .user(user -> user.text(promptProperties.classification())
                        .param("text", text)
                        .param("typeHint", typeHintInstruction(typeHint)))
                .call()
                .entity(ClassificationResultDto.class);
    }

    private String typeHintInstruction(AndyElementTypeDto typeHint) {
        return typeHint == null
                ? ""
                : "The user marked this input as " + typeHint + ". Always include this type and add further types only if the input clearly requires them.";
    }
}
