package co.com.hermes.calendar.notification.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Una notificación encolada (aviso inmediato o recordatorio) lista para enviarse en {@code sendAt}. */
@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private NotificationChannel channel;

    @Column(nullable = false, length = 254)
    private String recipient;

    @Column(nullable = false, length = 40)
    private String type;

    @Column(length = 200)
    private String subject;

    @Column(nullable = false, length = 8000)
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationStatus status;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts;

    @Column(name = "send_at", nullable = false)
    private OffsetDateTime sendAt;

    @Column(name = "last_error", length = 500)
    private String lastError;

    @Column(name = "appointment_id")
    private UUID appointmentId;

    @Column(name = "dedupe_key", length = 160)
    private String dedupeKey;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    protected Notification() {
    }

    public static Notification create(NotificationChannel channel, String recipient, String type,
                                      String subject, String body, OffsetDateTime sendAt,
                                      UUID appointmentId, String dedupeKey, int maxAttempts) {
        Notification n = new Notification();
        n.id = UUID.randomUUID();
        n.channel = channel;
        n.recipient = recipient;
        n.type = type;
        n.subject = subject;
        n.body = body;
        n.status = NotificationStatus.PENDING;
        n.attempts = 0;
        n.maxAttempts = maxAttempts;
        n.sendAt = sendAt;
        n.appointmentId = appointmentId;
        n.dedupeKey = dedupeKey;
        n.createdAt = OffsetDateTime.now();
        n.updatedAt = n.createdAt;
        return n;
    }

    public void markSent() {
        this.status = NotificationStatus.SENT;
        this.lastError = null;
        this.updatedAt = OffsetDateTime.now();
    }

    public void cancel() {
        this.status = NotificationStatus.CANCELLED;
        this.updatedAt = OffsetDateTime.now();
    }

    /**
     * Registra un fallo de envío: incrementa el intento y reprograma; si se agotan los intentos la deja
     * en FAILED. Devuelve true si todavía quedan reintentos.
     */
    public boolean recordFailure(String error, OffsetDateTime nextAttemptAt) {
        this.attempts += 1;
        this.lastError = error != null && error.length() > 500 ? error.substring(0, 500) : error;
        this.updatedAt = OffsetDateTime.now();
        if (this.attempts >= this.maxAttempts) {
            this.status = NotificationStatus.FAILED;
            return false;
        }
        this.status = NotificationStatus.PENDING;
        this.sendAt = nextAttemptAt;
        return true;
    }

    public UUID getId() {
        return id;
    }

    public NotificationChannel getChannel() {
        return channel;
    }

    public String getRecipient() {
        return recipient;
    }

    public String getType() {
        return type;
    }

    public String getSubject() {
        return subject;
    }

    public String getBody() {
        return body;
    }

    public NotificationStatus getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public OffsetDateTime getSendAt() {
        return sendAt;
    }

    public UUID getAppointmentId() {
        return appointmentId;
    }
}
