package co.com.hermes.calendar.payment.webhook;

import co.com.hermes.calendar.payment.gateway.FakeWompiGateway;
import co.com.hermes.calendar.payment.gateway.PaymentGateways;
import co.com.hermes.calendar.payment.merchant.GatewayCredentials;
import co.com.hermes.calendar.payment.merchant.PaymentProvider;
import co.com.hermes.calendar.payment.merchant.TenantPaymentConfigService;
import co.com.hermes.calendar.payment.model.OutboxMessage;
import co.com.hermes.calendar.payment.model.Payment;
import co.com.hermes.calendar.payment.model.PaymentStatus;
import co.com.hermes.calendar.payment.notification.NotificationClient;
import co.com.hermes.calendar.payment.repository.OutboxRepository;
import co.com.hermes.calendar.payment.repository.PaymentRepository;
import co.com.hermes.calendar.payment.repository.ProcessedWebhookEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentWebhookServiceTest {

    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final OutboxRepository outbox = mock(OutboxRepository.class);
    private final ProcessedWebhookEventRepository processed = mock(ProcessedWebhookEventRepository.class);
    private final NotificationClient notificationClient = mock(NotificationClient.class);
    private final TenantPaymentConfigService tenantConfig = mock(TenantPaymentConfigService.class);
    private final WebhookSignatureVerifier verifier = new WebhookSignatureVerifier();
    private final ObjectMapper objectMapper = new ObjectMapper();
    // El servicio delega parse+verify en el adaptador del proveedor (aquí el simulador, con HMAC).
    private final PaymentGateways gateways = new PaymentGateways(List.of(
            new FakeWompiGateway(RestClient.builder(), "http://sim", objectMapper, verifier)));
    private final PaymentWebhookService service = new PaymentWebhookService(
            payments, outbox, processed, notificationClient, tenantConfig, gateways);

    private static final String SECRET = "tenant-secret";
    private final UUID tenantId = UUID.randomUUID();

    private Payment pending() {
        return Payment.initiate(UUID.randomUUID(), UUID.randomUUID(), tenantId, UUID.randomUUID(),
                new BigDecimal("50000.00"), "COP", "FAKE_PSE");
    }

    private byte[] body(String eventId, String ref, String status) {
        return ("{\"eventId\":\"" + eventId + "\",\"providerReference\":\"" + ref + "\",\"status\":\"" + status + "\"}")
                .getBytes(StandardCharsets.UTF_8);
    }

    private Map<String, String> signed(byte[] raw) {
        return Map.of("X-Payment-Signature", verifier.sign(raw, SECRET));
    }

    private void tenantHasSecret() {
        when(tenantConfig.resolveCredentials(tenantId)).thenReturn(Optional.of(
                new GatewayCredentials(PaymentProvider.FAKE_PSE, "m", "pub", "priv", SECRET, null)));
    }

    @Test
    void paidEventWithValidSignatureMarksPaidAndQueuesOutbox() {
        Payment payment = pending();
        byte[] raw = body("evt_1", "ref_1", "PAID");
        when(processed.existsById("evt_1")).thenReturn(false);
        when(payments.findByProviderReference("ref_1")).thenReturn(Optional.of(payment));
        tenantHasSecret();

        service.handle("fake_pse", raw, signed(raw));

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PAID);
        verify(outbox).save(any(OutboxMessage.class));
        verify(notificationClient).emitPaymentConfirmed(any(), any(), any(), any(), any());
    }

    @Test
    void rejectsInvalidSignature() {
        Payment payment = pending();
        byte[] raw = body("evt_2", "ref_2", "PAID");
        when(processed.existsById("evt_2")).thenReturn(false);
        when(payments.findByProviderReference("ref_2")).thenReturn(Optional.of(payment));
        tenantHasSecret();

        assertThatThrownBy(() -> service.handle("fake_pse", raw, Map.of("X-Payment-Signature", "bad-signature")))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(org.springframework.http.HttpStatus.UNAUTHORIZED);
        verify(outbox, never()).save(any());
    }

    @Test
    void duplicateEventIsIgnored() {
        byte[] raw = body("evt_3", "ref_3", "PAID");
        when(processed.existsById("evt_3")).thenReturn(true);

        service.handle("fake_pse", raw, Map.of());

        verify(payments, never()).findByProviderReference(any());
        verify(outbox, never()).save(any());
    }
}
