package de.kirchrath.andy.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.api.TenantStatusDto;
import de.kirchrath.andy.tenant.api.TenantStatusEventDto;
import de.kirchrath.andy.tenant.data.entity.Tenant;
import de.kirchrath.andy.tenant.data.entity.TenantState;
import de.kirchrath.andy.tenant.data.repository.TenantRepository;
import de.kirchrath.andy.tenant.dto.admin.AuditDto;
import de.kirchrath.andy.tenant.dto.admin.TenantEventDataDto;
import de.kirchrath.andy.tenant.dto.admin.TenantEventDto;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@Import(TestcontainersConfig.class)
@TestPropertySource(properties = "app.tenant.migration-location=classpath:db/migration/tenant-test")
class AdminTenantEventIntegrationTest {

    private static final String TOPIC = "andy_tenant_status";
    private static final long TEN_MIB = 10_485_760L;

    @Autowired
    private TenantApplicationService applicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private TenantRepository repository;

    @MockitoBean
    private EventPublisher eventPublisher;

    @BeforeEach
    void clearEvents() {
        clearInvocations(eventPublisher);
    }

    @Test
    void thatATenantToSetUpShouldResultIntoAnActiveTenantWithTheDataOfAndyAdminAndReady() {
        // given
        var id = UUID.randomUUID();

        // when
        apply(id, 0, "PROVISIONING");

        // then
        var tenant = find(id).orElseThrow();
        assertThat(tenant.status()).isEqualTo(TenantState.ACTIVE);
        assertThat(tenant.name()).isEqualTo("Family");
        assertThat(tenant.maxFileSizeBytes()).isEqualTo(TEN_MIB);
        assertThat(tenant.adminVersion()).isZero();
        verify(eventPublisher).publish(TOPIC, id, new TenantStatusEventDto(id, TenantStatusDto.READY));
    }

    @Test
    void thatAnActiveTenantToSetUpAgainShouldResultIntoReadyAgain() {
        // given
        var id = UUID.randomUUID();
        apply(id, 0, "PROVISIONING");
        clearInvocations(eventPublisher);

        // when
        apply(id, 1, "PROVISIONING");

        // then
        assertThat(find(id).orElseThrow().status()).isEqualTo(TenantState.ACTIVE);
        verify(eventPublisher).publish(TOPIC, id, new TenantStatusEventDto(id, TenantStatusDto.READY));
    }

    @ParameterizedTest
    @CsvSource({"PROVISIONING", "ACTIVE"})
    void thatALockedTenantToSetUpOrActivateShouldResultIntoAMigratedActiveTenant(String status) {
        // given
        var id = UUID.randomUUID();
        apply(id, 0, "PROVISIONING");
        apply(id, 1, "LOCKED");
        clearInvocations(eventPublisher);

        // when
        apply(id, 2, status);

        // then
        assertThat(find(id).orElseThrow().status()).isEqualTo(TenantState.ACTIVE);
        verify(eventPublisher).publish(TOPIC, id, new TenantStatusEventDto(id, TenantStatusDto.READY));
    }

    @Test
    void thatAnActiveTenantThatIsRenamedShouldResultIntoTheNewNameWithoutReport() {
        // given
        var id = UUID.randomUUID();
        apply(id, 0, "PROVISIONING");
        clearInvocations(eventPublisher);

        // when
        apply(id, 1, "ACTIVE", "Big family", 2048);

        // then
        var tenant = find(id).orElseThrow();
        assertThat(tenant.status()).isEqualTo(TenantState.ACTIVE);
        assertThat(tenant.name()).isEqualTo("Big family");
        assertThat(tenant.maxFileSizeBytes()).isEqualTo(2048);
        assertThat(tenant.adminVersion()).isEqualTo(1);
        verify(eventPublisher, never()).publish(anyString(), any(), any());
    }

    @ParameterizedTest
    @CsvSource({"LOCKED", "DELETION_REQUESTED"})
    void thatALockedTenantInAndyAdminShouldResultIntoALockedTenant(String status) {
        // given
        var id = UUID.randomUUID();
        apply(id, 0, "PROVISIONING");

        // when
        apply(id, 1, status);

        // then
        assertThat(find(id).orElseThrow().status()).isEqualTo(TenantState.LOCKED);
    }

    @ParameterizedTest
    @CsvSource({"FAILED", "DELETED"})
    void thatAStatusWithoutActionShouldResultIntoTheSameStateWithTheNewData(String status) {
        // given
        var id = UUID.randomUUID();
        apply(id, 0, "PROVISIONING");
        clearInvocations(eventPublisher);

        // when
        apply(id, 1, status, "Club", 1024);

        // then
        var tenant = find(id).orElseThrow();
        assertThat(tenant.status()).isEqualTo(TenantState.ACTIVE);
        assertThat(tenant.name()).isEqualTo("Club");
        verify(eventPublisher, never()).publish(anyString(), any(), any());
    }

    @Test
    void thatATenantToDeleteShouldResultIntoNoTenantAndDeleted() {
        // given
        var id = UUID.randomUUID();
        apply(id, 0, "PROVISIONING");
        clearInvocations(eventPublisher);

        // when
        apply(id, 1, "DELETING");

        // then
        assertThat(find(id)).isEmpty();
        verify(eventPublisher).publish(TOPIC, id, new TenantStatusEventDto(id, TenantStatusDto.DELETED));
    }

    @Test
    void thatAnUnknownTenantToDeleteShouldResultIntoDeleted() {
        // given
        var id = UUID.randomUUID();

        // when
        apply(id, 3, "DELETING");

        // then
        assertThat(find(id)).isEmpty();
        verify(eventPublisher).publish(TOPIC, id, new TenantStatusEventDto(id, TenantStatusDto.DELETED));
    }

    @ParameterizedTest
    @CsvSource({"ACTIVE", "LOCKED", "FAILED"})
    void thatAnUnknownTenantInAnotherStatusShouldResultIntoNothing(String status) {
        // given
        var id = UUID.randomUUID();

        // when
        apply(id, 3, status);

        // then
        assertThat(find(id)).isEmpty();
        verify(eventPublisher, never()).publish(anyString(), any(), any());
    }

    @Test
    void thatAnOlderOrRepeatedEventShouldResultIntoNoChange() {
        // given
        var id = UUID.randomUUID();
        apply(id, 0, "PROVISIONING");
        apply(id, 2, "LOCKED");

        // when
        apply(id, 1, "ACTIVE");
        apply(id, 2, "ACTIVE");

        // then
        var tenant = find(id).orElseThrow();
        assertThat(tenant.status()).isEqualTo(TenantState.LOCKED);
        assertThat(tenant.adminVersion()).isEqualTo(2);
    }

    @Test
    void thatATenantCreatedWithoutAndyAdminShouldResultIntoTheDataOfTheFirstEvent() {
        // given
        var id = UUID.randomUUID();
        global(() -> applicationService.create(id, "Family"));

        // when
        apply(id, 0, "LOCKED");

        // then
        var tenant = find(id).orElseThrow();
        assertThat(tenant.status()).isEqualTo(TenantState.LOCKED);
        assertThat(tenant.adminVersion()).isZero();
    }

    @Test
    void thatTheOllamaPermissionOfAndyAdminShouldResultIntoOllamaAllowedAndNoPermissionIntoNot() {
        // given
        var allowed = UUID.randomUUID();
        var notAllowed = UUID.randomUUID();

        // when
        apply(allowed, 0, "PROVISIONING", "Family", TEN_MIB, true);
        apply(notAllowed, 0, "PROVISIONING");

        // then
        assertThat(global(() -> applicationService.ollamaAllowed(allowed))).isTrue();
        assertThat(global(() -> applicationService.ollamaAllowed(notAllowed))).isFalse();
        assertThat(global(() -> applicationService.ollamaAllowed(UUID.randomUUID()))).isFalse();
    }

    private void apply(UUID id, long version, String status) {
        apply(id, version, status, "Family", TEN_MIB);
    }

    private void apply(UUID id, long version, String status, String name, long maxFileSizeBytes) {
        apply(id, version, status, name, maxFileSizeBytes, false);
    }

    private void apply(UUID id, long version, String status, String name, long maxFileSizeBytes, boolean ollamaAllowed) {
        var event = new TenantEventDto()
                .id(id)
                .audit(new AuditDto().version(version))
                .data(new TenantEventDataDto()
                        .name(name)
                        .maxFileSizeBytes(maxFileSizeBytes)
                        .ollamaAllowed(ollamaAllowed)
                        .status(de.kirchrath.andy.tenant.dto.admin.TenantStatusDto.valueOf(status)));
        global(() -> applicationService.apply(event));
    }

    private Optional<Tenant> find(UUID id) {
        return global(() -> repository.findById(id));
    }

    private void global(Runnable action) {
        context.runGlobal(action);
    }

    private <T> T global(Supplier<T> action) {
        return context.callGlobal(action);
    }
}
