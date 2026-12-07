package de.kirchrath.andy.tag.services;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.platform.api.TagNames;
import de.kirchrath.andy.tag.data.entity.Tag;
import de.kirchrath.andy.tag.data.repository.TagRepository;

/** The tags of the tenant of the context, learned from the changes of its elements. */
@Service
@Transactional
public class TagDomainService {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("lastUsedAt"), Sort.Order.asc("name"));

    private final TagRepository tagRepository;

    public TagDomainService(TagRepository tagRepository) {
        this.tagRepository = tagRepository;
    }

    /** Remembers the tags as used at the given time; a tag already known keeps the later of both times. */
    public void learn(List<String> names, OffsetDateTime usedAt) {
        var normalized = TagNames.normalize(names, TagNames.MAX_PER_ELEMENT);
        if (normalized.isEmpty()) {
            return;
        }
        var known = tagRepository.findByNameIn(normalized).stream().collect(Collectors.toMap(Tag::name, Function.identity()));
        tagRepository.saveAll(normalized.stream().map(name -> learned(known, name, usedAt)).toList());
    }

    @Transactional(readOnly = true)
    public List<String> newest(int limit) {
        return tagRepository.findAllBy(NEWEST_FIRST, Limit.of(limit)).stream().map(Tag::name).toList();
    }

    private static Tag learned(Map<String, Tag> known, String name, OffsetDateTime usedAt) {
        var tag = known.get(name);
        if (tag == null) {
            return Tag.builder().name(name).lastUsedAt(usedAt).build();
        }
        return tag.lastUsedAt().isBefore(usedAt) ? tag.toBuilder().lastUsedAt(usedAt).build() : tag;
    }
}
