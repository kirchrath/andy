package de.kirchrath.andy.core.data.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Limit;
import org.springframework.data.repository.CrudRepository;

import de.kirchrath.andy.core.data.entity.CoreTag;
import de.kirchrath.andy.core.data.entity.LifeArea;

public interface CoreTagRepository extends CrudRepository<CoreTag, UUID> {

    List<CoreTag> findByAreaOrderByCreatedDateDesc(LifeArea area, Limit limit);

    boolean existsByAreaAndName(LifeArea area, String name);
}
