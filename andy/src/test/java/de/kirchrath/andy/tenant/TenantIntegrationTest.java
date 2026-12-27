package de.kirchrath.andy.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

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
import de.kirchrath.andy.platform.api.TenantAvailability;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.api.TenantStatusDto;
import de.kirchrath.andy.tenant.api.TenantStatusEventDto;
import de.kirchrath.andy.tenant.data.entity.TenantState;
import de.kirchrath.andy.tenant.data.repository.TenantRepository;
import de.kirchrath.andy.tenant.services.TenantApplicationService;
import de.kirchrath.andy.tenant.services.TenantSchemas;

@SpringBootTest
@Import(TestcontainersConfig.class)
@TestPropertySource(properties = "app.tenant.migration-location=classpath:db/migration/tenant-test")
class TenantIntegrationTest {

    private static final String TOPIC = "andy_tenant_status";

    @Autowired
    private TenantApplicationService applicationService;

    @Autowired
    private TenantSchemas schemas;

    @Autowired
    private TenantContext context;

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
        global(() -> applicationService.create(id, "Family"));

        // then
        var tenant = global(() -> repository.findById(id)).orElseThrow();
        assertThat(tenant.name()).isEqualTo("Family");
        assertThat(tenant.status()).isEqualTo(TenantState.ACTIVE);
        assertThat(tenant.schemaName()).isEqualTo("t_" + id.toString().replace("-", ""));
        assertThat(tenant.createdDate()).isNotNull();
        assertThat(tablesOf(tenant.schemaName())).contains("probe", "flyway_schema_history");
        verify(eventPublisher).publish(TOPIC, id, new TenantStatusEventDto(id, TenantStatusDto.READY));
    }

    @Test
    void thatSeveralInstancesStartingAtOnceShouldResultIntoOneMigratedSchema() {
        // given
        var schemaName = schemas.schemaName(UUID.randomUUID());

        // when
        var starts = IntStream.range(0, 3)
                .mapToObj(instance -> CompletableFuture.runAsync(
                        () -> context.runGlobal(() -> schemas.migrate(schemaName))))
                .toList();

        // then
        assertThat(starts).allSatisfy(start -> assertThat(start).succeedsWithin(Duration.ofSeconds(30)));
        assertThat(tablesOf(schemaName)).contains("probe", "flyway_schema_history");
    }

    @Test
    void thatCreatingAnActiveTenantAgainShouldResultIntoReadyAgain() {
        // given
        var id = UUID.randomUUID();
        global(() -> applicationService.create(id, "Family"));
        clearInvocations(eventPublisher);

        // when
        global(() -> applicationService.create(id, "Family"));

        // then
        verify(eventPublisher).publish(TOPIC, id, new TenantStatusEventDto(id, TenantStatusDto.READY));
        assertThat(global(() -> repository.findById(id)).orElseThrow().version()).isZero();
    }

    @Test
    void thatLockingAndUnlockingATenantShouldResultIntoAnActiveTenantAndReady() {
        // given
        var id = UUID.randomUUID();
        global(() -> applicationService.create(id, "Family"));
        global(() -> applicationService.lock(id));
        assertThat(global(() -> repository.findById(id)).orElseThrow().status()).isEqualTo(TenantState.LOCKED);
        clearInvocations(eventPublisher);

        // when
        global(() -> applicationService.unlock(id));

        // then
        assertThat(global(() -> repository.findById(id)).orElseThrow().status()).isEqualTo(TenantState.ACTIVE);
        verify(eventPublisher).publish(TOPIC, id, new TenantStatusEventDto(id, TenantStatusDto.READY));
    }

    @Test
    void thatDeletingATenantShouldResultIntoNoSchemaNoEntryAndDeleted() {
        // given
        var id = UUID.randomUUID();
        global(() -> applicationService.create(id, "Family"));
        var schemaName = global(() -> repository.findById(id)).orElseThrow().schemaName();

        // when
        global(() -> applicationService.delete(id));

        // then
        assertThat(global(() -> repository.findById(id))).isEmpty();
        assertThat(tablesOf(schemaName)).isEmpty();
        assertThat(global(() -> jdbcClient.sql("SELECT count(*) FROM information_schema.schemata WHERE schema_name = ?")
                .param(schemaName).query(Long.class).single())).isZero();
        verify(eventPublisher).publish(TOPIC, id, new TenantStatusEventDto(id, TenantStatusDto.DELETED));
    }

    @Test
    void thatAskingForTheAvailabilityOfTenantsShouldResultIntoActiveLockedAndUnknown() {
        // given
        var active = UUID.randomUUID();
        var locked = UUID.randomUUID();
        global(() -> applicationService.create(active, "Family"));
        global(() -> applicationService.create(locked, "Club"));
        global(() -> applicationService.lock(locked));

        // when
        var answers = global(() -> java.util.List.of(applicationService.availability(active),
                applicationService.availability(locked), applicationService.availability(UUID.randomUUID())));

        // then
        assertThat(answers).containsExactly(TenantAvailability.ACTIVE, TenantAvailability.LOCKED, TenantAvailability.UNKNOWN);
    }

    @Test
    void thatUsingTheDatabaseWithoutContextShouldResultIntoAnError() {
        // given
        var id = UUID.randomUUID();

        // when / then
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> repository.findById(id))
                .hasRootCauseInstanceOf(de.kirchrath.andy.platform.api.NoTenantContextException.class);
    }

    @Test
    void thatChangingAnUnknownTenantShouldResultIntoNothing() {
        // given
        var id = UUID.randomUUID();

        // when
        global(() -> applicationService.lock(id));
        global(() -> applicationService.unlock(id));
        global(() -> applicationService.delete(id));

        // then
        assertThat(global(() -> repository.findById(id))).isEmpty();
        verify(eventPublisher, never()).publish(anyString(), any(), any());
    }

    @Test
    void thatMigratingAllShouldResultIntoReadyForEachActiveTenant() {
        // given
        var id = UUID.randomUUID();
        global(() -> applicationService.create(id, "Family"));
        clearInvocations(eventPublisher);

        // when
        global(() -> applicationService.migrateAll());

        // then
        verify(eventPublisher).publish(TOPIC, id, new TenantStatusEventDto(id, TenantStatusDto.READY));
        assertThat(global(() -> repository.findById(id)).orElseThrow().status()).isEqualTo(TenantState.ACTIVE);
    }

    private java.util.List<String> tablesOf(String schemaName) {
        return global(() -> jdbcClient.sql("SELECT table_name FROM information_schema.tables WHERE table_schema = ?")
                .param(schemaName).query(String.class).list());
    }

    private void global(Runnable action) {
        context.runGlobal(action);
    }

    private <T> T global(java.util.function.Supplier<T> action) {
        return context.callGlobal(action);
    }
}
