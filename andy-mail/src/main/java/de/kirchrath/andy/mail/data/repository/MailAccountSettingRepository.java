package de.kirchrath.andy.mail.data.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.CrudRepository;

import de.kirchrath.andy.mail.data.entity.MailAccountSetting;

public interface MailAccountSettingRepository extends CrudRepository<MailAccountSetting, UUID> {

    List<MailAccountSetting> findAllByOrderByNameAsc();

    Optional<MailAccountSetting> findByName(String name);

    boolean existsByName(String name);
}
