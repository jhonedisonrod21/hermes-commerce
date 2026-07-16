package co.com.hermes.calendar.payment.merchant.web;

import co.com.hermes.calendar.payment.merchant.PaymentProvider;
import co.com.hermes.calendar.payment.merchant.TenantPaymentConfig;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;

/** Vista del perfil de cobro SIN secretos: solo indica si están configurados. */
@Schema(description = "Perfil de cobro del tenant (sin exponer credenciales).")
public record TenantPaymentConfigResponse(
        PaymentProvider provider,
        String merchantAccount,
        String publicKey,
        boolean enabled,
        boolean privateKeyConfigured,
        boolean eventsSecretConfigured,
        boolean integritySecretConfigured,
        OffsetDateTime updatedAt
) {
    public static TenantPaymentConfigResponse from(TenantPaymentConfig config) {
        return new TenantPaymentConfigResponse(
                config.getProvider(),
                config.getMerchantAccount(),
                config.getPublicKey(),
                config.isEnabled(),
                config.getPrivateKeyEnc() != null && !config.getPrivateKeyEnc().isBlank(),
                config.getEventsSecretEnc() != null && !config.getEventsSecretEnc().isBlank(),
                config.getIntegritySecretEnc() != null && !config.getIntegritySecretEnc().isBlank(),
                config.getUpdatedAt());
    }
}
