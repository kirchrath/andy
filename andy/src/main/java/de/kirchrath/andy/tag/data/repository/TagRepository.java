package de.kirchrath.andy.tag.data.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.ListCrudRepository;

import de.kirchrath.andy.tag.data.entity.Tag;

public interface TagRepository extends ListCrudRepository<Tag, UUID> {

    List<Tag> findByNameIn(Collection<String> names);

    List<Tag> findAllBy(Sort sort, Limit limit);
}
