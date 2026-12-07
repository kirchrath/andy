package de.kirchrath.andy.platform.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;

import de.kirchrath.andy.platform.api.NoTenantContextException;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantDataKeys;

class AesGcmTenantEncryptionTest {

    private static final String MASTER_KEY = Base64.getEncoder().encodeToString(new byte[32]);
    private static final String OTHER_MASTER_KEY = Base64.getEncoder().encodeToString(
            "another master key of 32 bytes!!".getBytes());

    private final TenantContext context = new TenantContext("andy");
    private final Map<UUID, String> keys = new HashMap<>();
    private final AesGcmTenantEncryption encryption = encryption(MASTER_KEY);

    private final UUID tenant = UUID.randomUUID();
    private final UUID otherTenant = UUID.randomUUID();

    @Test
    void thatEncryptingAndDecryptingInTheTenantShouldResultIntoTheValueWithADifferentCiphertextEachTime() {
        // given
        keys.put(tenant, encryption.newWrappedDataKey(tenant));

        // when
        var first = context.callInTenant(tenant, () -> encryption.encrypt("api-key ä"));
        var second = context.callInTenant(tenant, () -> encryption.encrypt("api-key ä"));

        // then
        assertThat(first).startsWith("1:").doesNotContain("api-key").isNotEqualTo(second);
        assertThat(context.callInTenant(tenant, () -> encryption.decrypt(first))).isEqualTo("api-key ä");
        assertThat(context.callInTenant(tenant, () -> encryption.decrypt(second))).isEqualTo("api-key ä");
    }

    @Test
    void thatEveryTenantShouldResultIntoItsOwnDataKey() {
        // given / when
        var key = encryption.newWrappedDataKey(tenant);
        var otherKey = encryption.newWrappedDataKey(tenant);

        // then
        assertThat(key).startsWith("1:").isNotEqualTo(otherKey);
    }

    @Test
    void thatAValueOfAnotherTenantShouldResultIntoAnError() {
        // given
        keys.put(tenant, encryption.newWrappedDataKey(tenant));
        keys.put(otherTenant, encryption.newWrappedDataKey(otherTenant));
        var value = context.callInTenant(tenant, () -> encryption.encrypt("secret"));

        // when / then
        assertThatThrownBy(() -> context.callInTenant(otherTenant, () -> encryption.decrypt(value)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void thatADataKeyMovedToAnotherTenantShouldResultIntoAnError() {
        // given
        keys.put(otherTenant, encryption.newWrappedDataKey(tenant));

        // when / then
        assertThatThrownBy(() -> context.callInTenant(otherTenant, () -> encryption.encrypt("secret")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void thatAnotherMasterKeyShouldResultIntoAnError() {
        // given
        keys.put(tenant, encryption.newWrappedDataKey(tenant));
        var other = encryption(OTHER_MASTER_KEY);

        // when / then
        assertThatThrownBy(() -> context.callInTenant(tenant, () -> other.encrypt("secret")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void thatATenantWithoutDataKeyShouldResultIntoAnError() {
        // given / when / then
        assertThatThrownBy(() -> context.callInTenant(tenant, () -> encryption.encrypt("secret")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("has no data key");
    }

    @Test
    void thatEncryptingWithoutTenantShouldResultIntoNoTenantContext() {
        // given / when / then
        assertThatThrownBy(() -> encryption.encrypt("secret")).isInstanceOf(NoTenantContextException.class);
        assertThatThrownBy(() -> context.callGlobal(() -> encryption.decrypt("1:AAAA")))
                .isInstanceOf(NoTenantContextException.class);
    }

    @Test
    void thatAValueInAnUnknownFormatOrChangedShouldResultIntoAnError() {
        // given
        keys.put(tenant, encryption.newWrappedDataKey(tenant));
        var value = context.callInTenant(tenant, () -> encryption.encrypt("secret"));
        var bytes = Base64.getDecoder().decode(value.substring(2));
        bytes[bytes.length - 1] ^= 1;
        var changed = "1:" + Base64.getEncoder().encodeToString(bytes);

        // when / then
        for (var invalid : new String[] {"secret", "2:" + value.substring(2), "1:" + "AAAA", changed}) {
            assertThatThrownBy(() -> context.callInTenant(tenant, () -> encryption.decrypt(invalid)))
                    .as(invalid)
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    private AesGcmTenantEncryption encryption(String masterKey) {
        var beans = new StaticListableBeanFactory();
        beans.addBean("dataKeys", (TenantDataKeys) id -> Optional.ofNullable(keys.get(id)));
        return new AesGcmTenantEncryption(new CryptoProperties(masterKey), context, beans.getBeanProvider(TenantDataKeys.class));
    }
}
