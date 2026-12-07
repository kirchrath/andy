package de.kirchrath.andy.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.tenant.api.TenantStatusDto;
import de.kirchrath.andy.tenant.api.TenantStatusEventDto;
import de.kirchrath.andy.tenant.data.entity.TenantState;
import de.kirchrath.andy.tenant.data.repository.TenantRepository;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@Import(TestcontainersConfig.class)
@TestPropertySource(properties = "app.tenant.migration-location=classpath:db/migration/tenant-test")
class TenantIntegrationTest {

    private static final String TOPIC = "andy_tenant_status";

    @Autowired
    private TenantApplicationService tenants;

    @Autowired
    private TenantRepository repository;

    @Autowired
    private JdbcClient jdbcClient;

    @MockitoBean
    private EventPublisher eventPublisher;

    @BeforeEach
    void clearEvents() {
        clearInvocations(eventPublisher);
    }

    @Test
    void thatCreatingATenantShouldResultIntoAMigratedSchemaAnActiveTenantAndReady() {
        // given
        var id = UUID.randomUUID();

        // when
        tenants.create(id, "Family");

        // then
        var tenant = repository.findById(id).orElseThrow();
        assertThat(tenant.name()).isEqualTo("Family");
        assertThat(tenant.status()).isEqualTo(TenantState.ACTIVE);
        assertThat(tenant.schemaName()).isEqualTo("t_" + id.toString().replace("-", ""));
        assertThat(tenant.createdDate()).isNotNull();
        assertThat(tablesOf(tenant.schemaName())).contains("probe", "flyway_schema_history");
        verify(eventPublisher).publish(TOPIC, id, new TenantStatusEventDto(id, TenantStatusDto.READY));
    }

    @Test
    void thatCreatingAnActiveTenantAgainShouldResultIntoReadyAgain() {
        // given
        var id = UUID.randomUUID();
        tenants.create(id, "Family");
        clearInvocations(eventPublisher);

        // when
        tenants.create(id, "Family");

        // then
        verify(eventPublisher).publish(TOPIC, id, new TenantStatusEventDto(id, TenantStatusDto.READY));
        assertThat(repository.findById(id).orElseThrow().version()).isZero();
    }

    @Test
    void thatLockingAndUnlockingATenantShouldResultIntoAnActiveTenantAndReady() {
        // given
        var id = UUID.randomUUID();
        tenants.create(id, "Family");
        tenants.lock(id);
        assertThat(repository.findById(id).orElseThrow().status()).isEqualTo(TenantState.LOCKED);
        clearInvocations(eventPublisher);

        // when
        tenants.unlock(id);

        // then
        assertThat(repository.findById(id).orElseThrow().status()).isEqualTo(TenantState.ACTIVE);
        verify(eventPublisher).publish(TOPIC, id, new TenantStatusEventDto(id, TenantStatusDto.READY));
    }

    @Test
    void thatDeletingATenantShouldResultIntoNoSchemaNoEntryAndDeleted() {
        // given
        var id = UUID.randomUUID();
        tenants.create(id, "Family");
        var schemaName = repository.findById(id).orElseThrow().schemaName();

        // when
        tenants.delete(id);

        // then
        assertThat(repository.findById(id)).isEmpty();
        assertThat(tablesOf(schemaName)).isEmpty();
        assertThat(jdbcClient.sql("SELECT count(*) FROM information_schema.schemata WHERE schema_name = ?")
                .param(schemaName).query(Long.class).single()).isZero();
        verify(eventPublisher).publish(TOPIC, id, new TenantStatusEventDto(id, TenantStatusDto.DELETED));
    }

    @Test
    void thatChangingAnUnknownTenantShouldResultIntoNothing() {
        // given
        var id = UUID.randomUUID();

        // when
        tenants.lock(id);
        tenants.unlock(id);
        tenants.delete(id);

        // then
        assertThat(repository.findById(id)).isEmpty();
        verify(eventPublisher, never()).publish(anyString(), any(), any());
    }

    @Test
    void thatMigratingTheActiveTenantsShouldResultIntoReadyForEach() {
        // given
        var id = UUID.randomUUID();
        tenants.create(id, "Family");
        clearInvocations(eventPublisher);

        // when
        tenants.migrateActive();

        // then
        verify(eventPublisher).publish(TOPIC, id, new TenantStatusEventDto(id, TenantStatusDto.READY));
        assertThat(repository.findById(id).orElseThrow().status()).isEqualTo(TenantState.ACTIVE);
    }

    private java.util.List<String> tablesOf(String schemaName) {
        return jdbcClient.sql("SELECT table_name FROM information_schema.tables WHERE table_schema = ?")
                .param(schemaName).query(String.class).list();
    }
}
