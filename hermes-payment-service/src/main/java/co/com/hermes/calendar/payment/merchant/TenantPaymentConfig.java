package co.com.hermes.calendar.payment.merchant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

/**
 * Perfil de cobro de un tenant. Los campos {@code *Enc} guardan el valor cifrado (AES-GCM); nunca se
 * exponen en claro en las APIs. Una fila por tenant.
 */
@Entity
@Table(name = "tenant_payment_config")
public class TenantPaymentConfig {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PaymentProvider provider;

    @Column(name = "merchant_account", length = 120)
    private String merchantAccount;

    @Column(name = "public_key", length = 255)
    private String publicKey;

    @Column(name = "private_key_enc", length = 1024)
    private String privateKeyEnc;

    @Column(name = "events_secret_enc", length = 1024)
    private String eventsSecretEnc;

    @Column(name = "integrity_secret_enc", length = 1024)
    private String integritySecretEnc;

    @Column(nullable = false)
    private boolean enabled;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    protected TenantPaymentConfig() {
    }

    public static TenantPaymentConfig create(UUID tenantId) {
        TenantPaymentConfig config = new TenantPaymentConfig();
        config.id = UUID.randomUUID();
        config.tenantId = tenantId;
        config.createdAt = OffsetDateTime.now(ZoneOffset.UTC);
        config.updatedAt = config.createdAt;
        return config;
    }

    /** Aplica los valores (los {@code *Enc} ya vienen cifrados por el servicio). */
    public void apply(PaymentProvider provider, String merchantAccount, String publicKey,
                      String privateKeyEnc, String eventsSecretEnc, String integritySecretEnc, boolean enabled) {
        this.provider = provider;
        this.merchantAccount = merchantAccount;
        this.publicKey = publicKey;
        if (privateKeyEnc != null) {
            this.privateKeyEnc = privateKeyEnc;
        }
        if (eventsSecretEnc != null) {
            this.eventsSecretEnc = eventsSecretEnc;
        }
        if (integritySecretEnc != null) {
            this.integritySecretEnc = integritySecretEnc;
        }
        this.enabled = enabled;
        this.updatedAt = OffsetDateTime.now(ZoneOffset.UTC);
    }

    public UUID getId() {
        return id;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public PaymentProvider getProvider() {
        return provider;
    }

    public String getMerchantAccount() {
        return merchantAccount;
    }

    public String getPublicKey() {
        return publicKey;
    }

    public String getPrivateKeyEnc() {
        return privateKeyEnc;
    }

    public String getEventsSecretEnc() {
        return eventsSecretEnc;
    }

    public String getIntegritySecretEnc() {
        return integritySecretEnc;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
