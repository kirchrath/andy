package de.kirchrath.andy.admin.services;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import de.kirchrath.andy.admin.TestcontainersConfig;
import de.kirchrath.andy.admin.data.entity.Tenant;
import de.kirchrath.andy.admin.data.entity.TenantStatus;
import de.kirchrath.andy.admin.data.repository.TenantRepository;

@SpringBootTest
@Import(TestcontainersConfig.class)
class TenantDeletionSchedulerIntegrationTest {

    @Autowired
    private TenantDeletionScheduler scheduler;

    @Autowired
    private TenantRepository tenantRepository;

    @BeforeEach
    void setUp() {
        tenantRepository.deleteAll();
    }

    @Test
    void thatRunningTheSchedulerShouldResultIntoDeletingOnlyTheTenantsWhoseDeletionDelayIsOver() {
        // given
        var now = OffsetDateTime.now();
        var expired = save(TenantStatus.DELETION_REQUESTED, now.minusMinutes(1));
        var pending = save(TenantStatus.DELETION_REQUESTED, now.plusDays(1));
        var unlocked = save(TenantStatus.ACTIVE, null);

        // when
        scheduler.deleteExpiredTenants();

        // then
        assertThat(tenantRepository.findById(expired.id())).get()
                .extracting(Tenant::status, Tenant::lastModifiedBy)
                .containsExactly(TenantStatus.DELETING, CurrentUser.SYSTEM);
        assertThat(tenantRepository.findById(pending.id())).get()
                .extracting(Tenant::status).isEqualTo(TenantStatus.DELETION_REQUESTED);
        assertThat(tenantRepository.findById(unlocked.id())).get()
                .extracting(Tenant::status).isEqualTo(TenantStatus.ACTIVE);
    }

    private Tenant save(TenantStatus status, OffsetDateTime deleteAfter) {
        return tenantRepository.save(Tenant.builder()
                .name("Club")
                .maxFileSizeBytes(1024)
                .ownerEmail("owner@example.org")
                .status(status)
                .deleteAfter(deleteAfter)
                .build());
    }
}
