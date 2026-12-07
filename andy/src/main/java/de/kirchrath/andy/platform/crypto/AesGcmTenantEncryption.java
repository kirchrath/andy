package de.kirchrath.andy.platform.crypto;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.springframework.beans.factory.ObjectProvider;

import de.kirchrath.andy.platform.api.NoTenantContextException;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantDataKeys;
import de.kirchrath.andy.platform.api.TenantEncryption;

/** Data keys wrapped with the master key, values encrypted with the data key of their tenant; both AES-256-GCM. */
public class AesGcmTenantEncryption implements TenantEncryption {

    private final AesGcm aesGcm = new AesGcm();
    private final byte[] masterKey;
    private final TenantContext context;
    private final ObjectProvider<TenantDataKeys> dataKeys;

    public AesGcmTenantEncryption(CryptoProperties properties, TenantContext context,
            ObjectProvider<TenantDataKeys> dataKeys) {
        this.masterKey = properties.masterKeyBytes();
        this.context = context;
        this.dataKeys = dataKeys;
    }

    @Override
    public String newWrappedDataKey(UUID tenantId) {
        return aesGcm.encrypt(masterKey, aesGcm.newKey(), associatedData(tenantId));
    }

    @Override
    public String encrypt(String plaintext) {
        var tenantId = currentTenant();
        return aesGcm.encrypt(dataKey(tenantId), plaintext.getBytes(StandardCharsets.UTF_8), associatedData(tenantId));
    }

    @Override
    public String decrypt(String ciphertext) {
        var tenantId = currentTenant();
        return new String(aesGcm.decrypt(dataKey(tenantId), ciphertext, associatedData(tenantId)), StandardCharsets.UTF_8);
    }

    private UUID currentTenant() {
        return context.current().orElseThrow(NoTenantContextException::new);
    }

    private byte[] dataKey(UUID tenantId) {
        var wrapped = dataKeys.getObject().wrappedDataKey(tenantId)
                .orElseThrow(() -> new IllegalStateException("Tenant " + tenantId + " has no data key"));
        return aesGcm.decrypt(masterKey, wrapped, associatedData(tenantId));
    }

    private static byte[] associatedData(UUID tenantId) {
        return tenantId.toString().getBytes(StandardCharsets.UTF_8);
    }
}
