package co.com.hermes.calendar.payment.webhook;

import co.com.hermes.calendar.payment.gateway.PaymentGatewayPort;
import co.com.hermes.calendar.payment.gateway.PaymentGateways;
import co.com.hermes.calendar.payment.merchant.GatewayCredentials;
import co.com.hermes.calendar.payment.merchant.PaymentProvider;
import co.com.hermes.calendar.payment.merchant.TenantPaymentConfigService;
import co.com.hermes.calendar.payment.model.OutboxMessage;
import co.com.hermes.calendar.payment.model.Payment;
import co.com.hermes.calendar.payment.model.ProcessedWebhookEvent;
import co.com.hermes.calendar.payment.notification.NotificationClient;
import co.com.hermes.calendar.payment.repository.OutboxRepository;
import co.com.hermes.calendar.payment.repository.PaymentRepository;
import co.com.hermes.calendar.payment.repository.ProcessedWebhookEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Procesa el webhook de la pasarela. Delega el <b>formato y la firma</b> al adaptador del proveedor
 * (resuelto por el segmento {@code {provider}} del path): cada proveedor sabe cómo parsear y verificar lo
 * suyo (HMAC en el simulador, checksum SHA256 en Wompi). La firma se valida con el <b>secreto de eventos
 * del tenant</b> dueño del pago (se localiza el pago por su referencia y se descifra su secreto). Es
 * idempotente (descarta eventos repetidos por {@code eventId}) y, al confirmar un cobro, escribe un
 * mensaje de outbox para que el relay confirme la cita en scheduling.
 */
@Service
public class PaymentWebhookService {

    private static final Logger log = LoggerFactory.getLogger(PaymentWebhookService.class);

    private final PaymentRepository payments;
    private final OutboxRepository outbox;
    private final ProcessedWebhookEventRepository processedEvents;
    private final NotificationClient notificationClient;
    private final TenantPaymentConfigService tenantConfig;
    private final PaymentGateways gateways;

    public PaymentWebhookService(PaymentRepository payments, OutboxRepository outbox,
                                 ProcessedWebhookEventRepository processedEvents,
                                 NotificationClient notificationClient,
                                 TenantPaymentConfigService tenantConfig, PaymentGateways gateways) {
        this.payments = payments;
        this.outbox = outbox;
        this.processedEvents = processedEvents;
        this.notificationClient = notificationClient;
        this.tenantConfig = tenantConfig;
        this.gateways = gateways;
    }

    /**
     * Verifica y procesa un webhook crudo. El orden importa: se parsea solo para localizar el pago
     * (dato no confiable aún), luego se verifica la firma con el secreto de su tenant y solo entonces
     * se aplica.
     */
    @Transactional
    public void handle(String provider, byte[] rawBody, Map<String, String> headers) {
        PaymentGatewayPort gateway = gateways.forProvider(resolveProvider(provider));

        WebhookEvent event = gateway.parseWebhook(rawBody);
        if (event.eventId() == null || event.eventId().isBlank() || event.providerReference() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Malformed webhook event");
        }
        if (processedEvents.existsById(event.eventId())) {
            log.debug("Webhook event {} already processed, ignoring", event.eventId());
            return;
        }

        Optional<Payment> match = payments.findByProviderReference(event.providerReference());
        if (match.isEmpty()) {
            // Referencia desconocida: no podemos verificar la firma; lo registramos y no reintentamos.
            log.warn("Webhook for unknown provider reference {} (event {})", event.providerReference(), event.eventId());
            processedEvents.save(ProcessedWebhookEvent.of(event.eventId(), provider));
            return;
        }
        Payment payment = match.get();

        // Verificación de firma con el secreto de eventos del tenant dueño del pago (esquema del proveedor).
        String secret = tenantConfig.resolveCredentials(payment.getTenantId())
                .map(GatewayCredentials::eventsSecret)
                .orElse(null);
        if (!gateway.verifyWebhook(rawBody, headers, secret)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid webhook signature");
        }

        if (event.isPaid()) {
            if (payment.isPending()) {
                payment.markPaid();
                payments.save(payment);
                outbox.save(OutboxMessage.of(payment.getId(), OutboxMessage.APPOINTMENT_CONFIRMED,
                        payment.getAppointmentId().toString()));
                log.info("Payment {} marked PAID; outbox confirmation queued for appointment {}",
                        payment.getId(), payment.getAppointmentId());
                notificationClient.emitPaymentConfirmed(payment.getId(), payment.getCustomerUserId(),
                        payment.getAmount(), payment.getCurrency(), payment.getAppointmentId());
            }
            // Si ya estaba PAID es un reintento del proveedor: no-op idempotente.
        } else if (event.isFailed() && payment.isPending()) {
            payment.markFailed();
            payments.save(payment);
            log.info("Payment {} marked FAILED by provider", payment.getId());
        }
        // PENDING (u otros estados intermedios): no cambia el estado del pago, pero se marca procesado.

        processedEvents.save(ProcessedWebhookEvent.of(event.eventId(), provider));
    }

    /** Mapea el segmento del path (p. ej. {@code wompi}, {@code fake_pse}) al proveedor. */
    private static PaymentProvider resolveProvider(String provider) {
        try {
            return PaymentProvider.valueOf(provider.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown payment provider: " + provider);
        }
    }
}
