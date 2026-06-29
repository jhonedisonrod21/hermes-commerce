package co.com.hermes.calendar.notification.ingest;

import co.com.hermes.calendar.notification.client.IdentityClient;
import co.com.hermes.calendar.notification.client.UserContact;
import co.com.hermes.calendar.notification.model.Notification;
import co.com.hermes.calendar.notification.model.NotificationChannel;
import co.com.hermes.calendar.notification.model.NotificationDraft;
import co.com.hermes.calendar.notification.model.NotificationStatus;
import co.com.hermes.calendar.notification.render.EmailRenderer;
import co.com.hermes.calendar.notification.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Traduce los eventos de cita/pago en notificaciones encoladas: el aviso inmediato por email y, para
 * las citas confirmadas/reprogramadas, los recordatorios por SMS (24h y 1h antes). Resuelve el
 * contacto del cliente en identity. La cancelación/reprogramación retira los recordatorios pendientes.
 */
@Service
public class NotificationIngestService {

    private static final Logger log = LoggerFactory.getLogger(NotificationIngestService.class);
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd/MM/yyyy 'a las' HH:mm");
    private static final String REMINDER_TYPE = "APPOINTMENT_REMINDER";
    private static final int MAX_ATTEMPTS = 3;
    private static final String KEY_OFFERING_NAME = "offeringName";
    private static final String KEY_WHEN_TEXT = "whenText";

    // Antelaciones de los recordatorios por SMS.
    private static final Duration[] REMINDER_LEADS = { Duration.ofHours(24), Duration.ofHours(1) };
    private static final String[] REMINDER_LABELS = { "24h", "1h" };

    private final IdentityClient identity;
    private final EmailRenderer email;
    private final NotificationRepository notifications;
    private final Clock clock;

    public NotificationIngestService(IdentityClient identity, EmailRenderer email,
                                     NotificationRepository notifications, Clock clock) {
        this.identity = identity;
        this.email = email;
        this.notifications = notifications;
        this.clock = clock;
    }

    @Transactional
    public void handleAppointmentEvent(AppointmentEventRequest event) {
        UserContact contact = identity.findContact(event.customerUserId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer contact not found"));

        String offering = (event.offeringName() == null || event.offeringName().isBlank())
                ? "tu cita" : event.offeringName();
        String whenText = event.slotStart().format(WHEN);

        switch (event.type()) {
            case CONFIRMED -> {
                enqueueEmail(contact, "APPOINTMENT_CONFIRMED", "Tu cita está confirmada",
                        email.render("appointment-confirmed", Map.of(KEY_OFFERING_NAME, offering, KEY_WHEN_TEXT, whenText)),
                        event.appointmentId());
                scheduleReminders(contact, event, offering, whenText);
            }
            case CANCELLED -> {
                cancelPendingReminders(event.appointmentId());
                enqueueEmail(contact, "APPOINTMENT_CANCELLED", "Tu cita fue cancelada",
                        email.render("appointment-cancelled", Map.of(KEY_OFFERING_NAME, offering, KEY_WHEN_TEXT, whenText)),
                        event.appointmentId());
            }
            case EXPIRED -> {
                cancelPendingReminders(event.appointmentId());
                enqueueEmail(contact, "APPOINTMENT_EXPIRED", "Tu reserva expiró",
                        email.render("appointment-expired", Map.of(KEY_OFFERING_NAME, offering, KEY_WHEN_TEXT, whenText)),
                        event.appointmentId());
            }
            case RESCHEDULED -> {
                cancelPendingReminders(event.appointmentId());
                enqueueEmail(contact, "APPOINTMENT_RESCHEDULED", "Tu cita fue reprogramada",
                        email.render("appointment-rescheduled", Map.of(KEY_OFFERING_NAME, offering, KEY_WHEN_TEXT, whenText)),
                        event.appointmentId());
                scheduleReminders(contact, event, offering, whenText);
            }
        }
    }

    @Transactional
    public void handlePasswordReset(PasswordResetEventRequest event) {
        String body = email.render("password-reset", Map.of(
                "resetUrl", event.resetUrl(),
                "expiresMinutes", event.expiresMinutes(),
                "displayName", event.displayName() == null ? "" : event.displayName()));
        // Sin dedupeKey: cada solicitud genera un token nuevo y es un envío legítimo.
        enqueue(new NotificationDraft(NotificationChannel.EMAIL, event.email(), "PASSWORD_RESET",
                "Restablece tu contraseña", body, OffsetDateTime.now(clock), null, null));
    }

    @Transactional
    public void handlePaymentEvent(PaymentEventRequest event) {
        UserContact contact = identity.findContact(event.customerUserId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer contact not found"));

        String amountText = event.amount().stripTrailingZeros().toPlainString() + " " + event.currency();
        enqueue(new NotificationDraft(NotificationChannel.EMAIL, contact.email(), "PAYMENT_CONFIRMED", "Pago recibido",
                email.render("payment-confirmed", Map.of("amountText", amountText)),
                OffsetDateTime.now(clock), event.appointmentId(), "PAYMENT:" + event.paymentId()));
    }

    private void scheduleReminders(UserContact contact, AppointmentEventRequest event, String offering, String whenText) {
        if (!contact.hasPhone()) {
            log.info("No phone for user {}; skipping SMS reminders for appointment {}",
                    event.customerUserId(), event.appointmentId());
            return;
        }
        String body = "Hermes: recordatorio de " + offering + " el " + whenText + ".";
        OffsetDateTime now = OffsetDateTime.now(clock);
        for (int i = 0; i < REMINDER_LEADS.length; i++) {
            // slotStart es hora local de pared; el contenedor MySQL corre en UTC (zona horaria pendiente).
            OffsetDateTime sendAt = event.slotStart().minus(REMINDER_LEADS[i]).atOffset(ZoneOffset.UTC);
            if (sendAt.isAfter(now)) {
                enqueue(new NotificationDraft(NotificationChannel.SMS, contact.phone(), REMINDER_TYPE, null, body,
                        sendAt, event.appointmentId(), event.appointmentId() + ":REMINDER:" + REMINDER_LABELS[i]));
            }
        }
    }

    private void cancelPendingReminders(UUID appointmentId) {
        List<Notification> pending = notifications.findByAppointmentIdAndStatus(appointmentId, NotificationStatus.PENDING);
        pending.stream()
                .filter(n -> REMINDER_TYPE.equals(n.getType()))
                .forEach(Notification::cancel);
    }

    private void enqueueEmail(UserContact contact, String type, String subject, String body, UUID appointmentId) {
        if (!contact.hasEmail()) {
            log.warn("No email for user; skipping {} email", type);
            return;
        }
        enqueue(new NotificationDraft(NotificationChannel.EMAIL, contact.email(), type, subject, body,
                OffsetDateTime.now(clock), appointmentId, appointmentId + ":" + type));
    }

    private void enqueue(NotificationDraft draft) {
        if (draft.dedupeKey() != null && notifications.existsByDedupeKey(draft.dedupeKey())) {
            log.debug("Notification {} already queued, skipping", draft.dedupeKey());
            return;
        }
        notifications.save(Notification.create(draft, MAX_ATTEMPTS));
    }
}
