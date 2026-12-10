package de.kirchrath.andy.tag.inbound;

import java.util.List;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.KnownTags;
import de.kirchrath.andy.tag.services.TagApplicationService;

@Component
public class TagKnownTags implements KnownTags {

    static final int LIMIT = 50;

    private final TagApplicationService applicationService;

    public TagKnownTags(TagApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @Override
    public List<String> newest() {
        return applicationService.newest(LIMIT);
    }
}
