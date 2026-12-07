package de.kirchrath.andy.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.tenant.data.entity.Tenant;
import de.kirchrath.andy.tenant.data.repository.TenantRepository;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@Import(TestcontainersConfig.class)
@TestPropertySource(properties = "app.tenant.migration-location=classpath:db/migration/tenant-test")
class TenantEncryptionIntegrationTest {

    @Autowired
    private TenantApplicationService applicationService;

    @Autowired
    private TenantRepository repository;

    @Autowired
    private TenantContext context;

    @Autowired
    private TenantEncryption encryption;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @MockitoBean
    private EventPublisher eventPublisher;

    @Test
    void thatCreatingTenantsShouldResultIntoOwnWrappedDataKeysInTheRegister() {
        // given
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();

        // when
        context.runGlobal(() -> {
            applicationService.create(first, "Family");
            applicationService.create(second, "Club");
        });

        // then
        var firstKey = context.callGlobal(() -> repository.findById(first)).map(Tenant::dataKey).orElseThrow();
        var secondKey = context.callGlobal(() -> repository.findById(second)).map(Tenant::dataKey).orElseThrow();
        assertThat(firstKey).startsWith("1:").isNotEqualTo(secondKey);
    }

    @Test
    void thatEncryptingInATransactionOfTheTenantShouldResultIntoTheValueAgain() {
        // given
        var tenant = UUID.randomUUID();
        context.runGlobal(() -> applicationService.create(tenant, "Family"));

        // when
        var decrypted = context.callInTenant(tenant, () -> transactionTemplate.execute(status ->
                encryption.decrypt(encryption.encrypt("api-key"))));

        // then
        assertThat(decrypted).isEqualTo("api-key");
    }

    @Test
    void thatDeletingATenantShouldResultIntoValuesThatCannotBeDecryptedAnyMore() {
        // given
        var tenant = UUID.randomUUID();
        context.runGlobal(() -> applicationService.create(tenant, "Family"));
        var value = context.callInTenant(tenant, () -> encryption.encrypt("api-key"));

        // when
        context.runGlobal(() -> applicationService.delete(tenant));

        // then
        assertThatThrownBy(() -> context.callInTenant(tenant, () -> encryption.decrypt(value)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("has no data key");
    }
}
