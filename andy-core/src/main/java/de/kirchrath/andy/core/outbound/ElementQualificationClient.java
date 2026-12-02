package de.kirchrath.andy.core.outbound;

import de.kirchrath.andy.platform.ai.AreaChatClients;
import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.core.dto.QualificationResultDto;

@Component
public class ElementQualificationClient {

    private static final String NO_TAGS = "(none yet)";

    private final AreaChatClients areaChatClients;

    public ElementQualificationClient(AreaChatClients areaChatClients) {
        this.areaChatClients = areaChatClients;
    }

    /** Asks the provider of the life area, so that an input never leaves the provider chosen for its area. */
    public <D> QualificationResultDto<D> qualify(
            LifeArea area,
            Resource prompt,
            String text,
            OffsetDateTime referenceTime,
            List<String> knownTags,
            ParameterizedTypeReference<QualificationResultDto<D>> resultType) {
        return areaChatClients.of(area.name()).prompt()
                .user(user -> user.text(prompt)
                        .param("text", text)
                        .param("referenceTime", referenceTime.toString())
                        .param("knownTags", knownTags.isEmpty() ? NO_TAGS : String.join(", ", knownTags)))
                .call()
                .entity(resultType);
    }
}
