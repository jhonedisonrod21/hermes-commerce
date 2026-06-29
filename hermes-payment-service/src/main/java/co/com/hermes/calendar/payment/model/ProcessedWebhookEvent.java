package co.com.hermes.calendar.payment.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** Marca de un webhook ya procesado (idempotencia): la PK es el eventId que envía el proveedor. */
@Entity
@Table(name = "processed_webhook_events")
public class ProcessedWebhookEvent {

    @Id
    @Column(name = "event_id", length = 120)
    private String eventId;

    @Column(nullable = false, length = 40)
    private String provider;

    @Column(name = "processed_at", nullable = false)
    private OffsetDateTime processedAt;

    protected ProcessedWebhookEvent() {
    }

    public static ProcessedWebhookEvent of(String eventId, String provider) {
        ProcessedWebhookEvent event = new ProcessedWebhookEvent();
        event.eventId = eventId;
        event.provider = provider;
        event.processedAt = OffsetDateTime.now(ZoneOffset.UTC);
        return event;
    }

    public String getEventId() {
        return eventId;
    }
}
