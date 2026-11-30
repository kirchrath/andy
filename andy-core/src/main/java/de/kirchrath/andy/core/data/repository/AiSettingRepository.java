package de.kirchrath.andy.core.data.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.CrudRepository;

import de.kirchrath.andy.core.data.entity.AiSetting;
import de.kirchrath.andy.core.data.entity.LifeArea;

public interface AiSettingRepository extends CrudRepository<AiSetting, UUID> {

    Optional<AiSetting> findByArea(LifeArea area);
}
