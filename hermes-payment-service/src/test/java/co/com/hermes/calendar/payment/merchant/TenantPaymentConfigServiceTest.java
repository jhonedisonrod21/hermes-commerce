package co.com.hermes.calendar.payment.merchant;

import co.com.hermes.calendar.payment.merchant.web.TenantPaymentConfigRequest;
import co.com.hermes.calendar.payment.merchant.web.TenantPaymentConfigResponse;
import co.com.hermes.calendar.payment.security.CryptoService;
import org.junit.jupiter.api.Test;

import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TenantPaymentConfigServiceTest {

    private final TenantPaymentConfigRepository repo = mock(TenantPaymentConfigRepository.class);
    private final CryptoService crypto = new CryptoService(
            Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes()));
    private final TenantPaymentConfigService service = new TenantPaymentConfigService(repo, crypto);

    private final UUID tenantId = UUID.randomUUID();

    @Test
    void upsertEncryptsSecretsAndHidesThemInResponse() {
        when(repo.findByTenantId(tenantId)).thenReturn(Optional.empty());
        when(repo.save(any(TenantPaymentConfig.class))).thenAnswer(i -> i.getArgument(0));

        TenantPaymentConfigResponse response = service.upsert(tenantId, new TenantPaymentConfigRequest(
                PaymentProvider.FAKE_PSE, "merchant_1", "pub_key", "priv_secret", "events_secret", "integrity_secret", true));

        // La respuesta no expone secretos, solo indica que están configurados.
        assertThat(response.provider()).isEqualTo(PaymentProvider.FAKE_PSE);
        assertThat(response.publicKey()).isEqualTo("pub_key");
        assertThat(response.privateKeyConfigured()).isTrue();
        assertThat(response.eventsSecretConfigured()).isTrue();
        assertThat(response.integritySecretConfigured()).isTrue();
    }

    @Test
    void resolveCredentialsDecryptsForEnabledTenant() {
        TenantPaymentConfig config = TenantPaymentConfig.create(tenantId);
        config.apply(PaymentProvider.FAKE_PSE, "merchant_1", "pub_key",
                crypto.encrypt("priv_secret"), crypto.encrypt("events_secret"), crypto.encrypt("integrity_secret"), true);
        when(repo.findByTenantId(tenantId)).thenReturn(Optional.of(config));

        GatewayCredentials creds = service.resolveCredentials(tenantId).orElseThrow();

        assertThat(creds.privateKey()).isEqualTo("priv_secret");
        assertThat(creds.eventsSecret()).isEqualTo("events_secret");
        assertThat(creds.integritySecret()).isEqualTo("integrity_secret");
    }

    @Test
    void resolveCredentialsEmptyWhenDisabled() {
        TenantPaymentConfig config = TenantPaymentConfig.create(tenantId);
        config.apply(PaymentProvider.FAKE_PSE, "m", "pub", crypto.encrypt("x"), crypto.encrypt("y"), null, false);
        when(repo.findByTenantId(tenantId)).thenReturn(Optional.of(config));

        assertThat(service.resolveCredentials(tenantId)).isEmpty();
    }
}
