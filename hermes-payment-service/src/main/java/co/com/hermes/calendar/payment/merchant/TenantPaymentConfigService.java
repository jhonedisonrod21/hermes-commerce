package co.com.hermes.calendar.payment.merchant;

import co.com.hermes.calendar.payment.merchant.web.TenantPaymentConfigRequest;
import co.com.hermes.calendar.payment.merchant.web.TenantPaymentConfigResponse;
import co.com.hermes.calendar.payment.security.CryptoService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

/**
 * Gestiona el perfil de cobro de cada tenant. Cifra las credenciales sensibles antes de persistir y
 * nunca las devuelve en claro por la API. El tenant siempre proviene del JWT (nunca del cliente).
 */
@Service
public class TenantPaymentConfigService {

    private final TenantPaymentConfigRepository repository;
    private final CryptoService crypto;

    public TenantPaymentConfigService(TenantPaymentConfigRepository repository, CryptoService crypto) {
        this.repository = repository;
        this.crypto = crypto;
    }

    @Transactional
    public TenantPaymentConfigResponse upsert(UUID tenantId, TenantPaymentConfigRequest request) {
        TenantPaymentConfig config = repository.findByTenantId(tenantId)
                .orElseGet(() -> TenantPaymentConfig.create(tenantId));
        boolean enabled = request.enabled() == null || request.enabled();
        config.apply(
                request.provider(),
                blankToNull(request.merchantAccount()),
                blankToNull(request.publicKey()),
                encryptIfPresent(request.privateKey()),
                encryptIfPresent(request.eventsSecret()),
                encryptIfPresent(request.integritySecret()),
                enabled);
        return TenantPaymentConfigResponse.from(repository.save(config));
    }

    @Transactional(readOnly = true)
    public TenantPaymentConfigResponse get(UUID tenantId) {
        return TenantPaymentConfigResponse.from(require(tenantId));
    }

    @Transactional
    public void delete(UUID tenantId) {
        repository.findByTenantId(tenantId).ifPresent(repository::delete);
    }

    /** Credenciales descifradas del tenant para cobrar; vacío si no hay perfil o está deshabilitado. */
    @Transactional(readOnly = true)
    public Optional<GatewayCredentials> resolveCredentials(UUID tenantId) {
        return repository.findByTenantId(tenantId)
                .filter(TenantPaymentConfig::isEnabled)
                .map(c -> new GatewayCredentials(
                        c.getProvider(),
                        c.getMerchantAccount(),
                        c.getPublicKey(),
                        crypto.decrypt(c.getPrivateKeyEnc()),
                        crypto.decrypt(c.getEventsSecretEnc()),
                        crypto.decrypt(c.getIntegritySecretEnc())));
    }

    private TenantPaymentConfig require(UUID tenantId) {
        return repository.findByTenantId(tenantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No payment config for tenant"));
    }

    private String encryptIfPresent(String value) {
        String trimmed = blankToNull(value);
        return trimmed == null ? null : crypto.encrypt(trimmed);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
