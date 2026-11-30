package de.kirchrath.andy.alert.data.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.repository.CrudRepository;

import de.kirchrath.andy.alert.data.entity.AlertTag;

public interface AlertTagRepository extends CrudRepository<AlertTag, UUID> {

    List<AlertTag> findByAlertId(UUID alertId);

    List<AlertTag> findByAlertIdIn(Collection<UUID> alertIds);

    List<AlertTag> findByTag(String tag);

    void deleteByAlertId(UUID alertId);
}
