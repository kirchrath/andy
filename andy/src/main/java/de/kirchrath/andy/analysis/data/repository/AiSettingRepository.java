package de.kirchrath.andy.analysis.data.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;

import de.kirchrath.andy.analysis.data.entity.AiSetting;

public interface AiSettingRepository extends ListCrudRepository<AiSetting, UUID> {

    /** The setting of the tenant; the table has at most one row. */
    default Optional<AiSetting> findSetting() {
        return findAll().stream().findFirst();
    }
}
