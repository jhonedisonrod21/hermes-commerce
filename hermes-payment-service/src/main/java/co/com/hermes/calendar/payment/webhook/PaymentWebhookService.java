package co.com.hermes.calendar.payment.webhook;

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

import java.util.Optional;

/**
 * Procesa el desenlace de un pago notificado por la pasarela. Es idempotente (descarta eventos ya
 * vistos por su {@code eventId}) y, al confirmar un cobro, escribe en la misma transacción un mensaje
 * de outbox para que el relay confirme la cita en scheduling.
 */
@Service
public class PaymentWebhookService {

    private static final Logger log = LoggerFactory.getLogger(PaymentWebhookService.class);

    private final PaymentRepository payments;
    private final OutboxRepository outbox;
    private final ProcessedWebhookEventRepository processedEvents;
    private final NotificationClient notificationClient;

    public PaymentWebhookService(PaymentRepository payments, OutboxRepository outbox,
                                 ProcessedWebhookEventRepository processedEvents,
                                 NotificationClient notificationClient) {
        this.payments = payments;
        this.outbox = outbox;
        this.processedEvents = processedEvents;
        this.notificationClient = notificationClient;
    }

    @Transactional
    public void handle(String provider, WebhookEvent event) {
        if (event.eventId() == null || event.eventId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing eventId");
        }
        if (processedEvents.existsById(event.eventId())) {
            log.debug("Webhook event {} already processed, ignoring", event.eventId());
            return;
        }

        Optional<Payment> match = payments.findByProviderReference(event.providerReference());
        if (match.isEmpty()) {
            // Referencia desconocida: registramos el evento para no reintentarlo en bucle.
            log.warn("Webhook for unknown provider reference {} (event {})", event.providerReference(), event.eventId());
            processedEvents.save(ProcessedWebhookEvent.of(event.eventId(), provider));
            return;
        }

        Payment payment = match.get();
        if (event.isPaid()) {
            if (payment.isPending()) {
                payment.markPaid();
                payments.save(payment);
                outbox.save(OutboxMessage.of(payment.getId(), OutboxMessage.APPOINTMENT_CONFIRMED,
                        payment.getAppointmentId().toString()));
                log.info("Payment {} marked PAID; outbox confirmation queued for appointment {}",
                        payment.getId(), payment.getAppointmentId());
                // Recibo al cliente (best-effort; el outbox confirma la cita por separado).
                notificationClient.emitPaymentConfirmed(payment.getId(), payment.getCustomerUserId(),
                        payment.getAmount(), payment.getCurrency(), payment.getAppointmentId());
            }
            // Si ya estaba PAID es un reintento del proveedor: no-op idempotente.
        } else if (payment.isPending()) {
            payment.markFailed();
            payments.save(payment);
            log.info("Payment {} marked FAILED by provider", payment.getId());
        }

        processedEvents.save(ProcessedWebhookEvent.of(event.eventId(), provider));
    }
}
