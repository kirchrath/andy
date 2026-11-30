package de.kirchrath.andy.mail.data.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.CrudRepository;

import de.kirchrath.andy.mail.data.entity.MailDirectorySetting;

public interface MailDirectorySettingRepository extends CrudRepository<MailDirectorySetting, UUID> {

    List<MailDirectorySetting> findAllByOrderByNameAsc();

    Optional<MailDirectorySetting> findByName(String name);

    boolean existsByName(String name);
}
