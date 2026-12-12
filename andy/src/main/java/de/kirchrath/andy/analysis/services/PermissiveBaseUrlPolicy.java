package de.kirchrath.andy.analysis.services;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.data.entity.AiProviderType;

/** Only for the end-to-end environment (`app.allow-private-hosts=true`), where the AI stub is in the private network. */
@Component
@Primary
@ConditionalOnProperty(prefix = "app", name = "allow-private-hosts", havingValue = "true")
public class PermissiveBaseUrlPolicy implements BaseUrlPolicy {

    @Override
    public boolean ollamaAllowed() {
        return true;
    }

    @Override
    public void check(AiProviderType type, String baseUrl) {
        // Nothing to check.
    }
}
