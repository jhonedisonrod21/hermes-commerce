package co.com.hermes.calendar.notification.model;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Datos de una notificación a encolar. Agrupa los campos para que la creación y el encolado no
 * arrastren listas largas de parámetros. El {@code dedupeKey} puede ser null (envío sin deduplicación).
 */
public record NotificationDraft(
        NotificationChannel channel,
        String recipient,
        String type,
        String subject,
        String body,
        OffsetDateTime sendAt,
        UUID appointmentId,
        String dedupeKey
) {
}
