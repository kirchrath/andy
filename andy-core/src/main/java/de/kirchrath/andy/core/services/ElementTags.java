package de.kirchrath.andy.core.services;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Stream;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.core.data.entity.CoreTag;
import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.core.data.repository.CoreTagRepository;

/**
 * The tags of elements: the AI proposes at most {@value #MAX_TAGS} short, lowercase tags per element and is offered the
 * tags of the life area that exist already, so that it reuses them instead of inventing synonyms. Tag names never go to
 * the AI provider of another life area.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class ElementTags {

    public static final int MAX_TAGS = 5;
    public static final int MAX_LENGTH = 30;
    private static final int KNOWN_LIMIT = 50;

    private final CoreTagRepository coreTagRepository;

    public ElementTags(CoreTagRepository coreTagRepository) {
        this.coreTagRepository = coreTagRepository;
    }

    /** Trimmed, lowercase, single spaces, without a leading "#", cut to the maximum length, no duplicates, at most 5. */
    @Transactional(propagation = Propagation.SUPPORTS)
    public List<String> normalize(List<String> tags) {
        return normalizeAll(tags).limit(MAX_TAGS).toList();
    }

    private Stream<String> normalizeAll(List<String> tags) {
        if (tags == null) {
            return Stream.empty();
        }
        return tags.stream()
                .filter(Objects::nonNull)
                .map(tag -> tag.strip().replaceFirst("^#+", "").strip().toLowerCase(Locale.ROOT).replaceAll("\\s+", " "))
                .map(tag -> tag.length() > MAX_LENGTH ? tag.substring(0, MAX_LENGTH).strip() : tag)
                .filter(tag -> !tag.isEmpty())
                .distinct();
    }

    /** The tags that were assigned in the life area, the newest first. */
    public List<String> known(LifeArea area) {
        return coreTagRepository.findByAreaOrderByCreatedDateDesc(area, Limit.of(KNOWN_LIMIT)).stream()
                .map(CoreTag::name)
                .toList();
    }

    /**
     * Remembers the tags of the area, however many there are: the tags of the element services include those the user
     * added, not only the (at most 5) of the AI.
     */
    public void learn(LifeArea area, List<String> tags) {
        normalizeAll(tags)
                .filter(tag -> !coreTagRepository.existsByAreaAndName(area, tag))
                .forEach(tag -> coreTagRepository.save(new CoreTag(null, area, tag, null, null, null)));
    }
}
