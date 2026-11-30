package de.kirchrath.andy.core.services;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.core.data.entity.LifeArea;

/** Learns the tags that the element services publish, so that the AI knows all tags in use, the user's own included. */
@Service
@Transactional
public class ElementTagDomainService {

    private final ElementTags elementTags;

    public ElementTagDomainService(ElementTags elementTags) {
        this.elementTags = elementTags;
    }

    public void learn(String area, List<String> tags) {
        elementTags.learn(LifeArea.valueOf(area), tags);
    }
}
