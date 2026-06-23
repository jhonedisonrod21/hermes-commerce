package co.com.hermes.calendar.notification.ingest;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;
import java.util.UUID;

/** Evento de ciclo de vida de una cita que dispara notificaciones. Lo emite scheduling. */
@Schema(description = "Evento de cita (confirmada/cancelada/reprogramada) para notificar.")
public record AppointmentEventRequest(
        @NotNull AppointmentEventType type,
        @NotNull UUID appointmentId,
        @NotNull UUID customerUserId,
        @Schema(description = "Nombre del servicio (opcional, mejora el mensaje).", example = "Consulta general")
        String offeringName,
        @NotNull LocalDateTime slotStart
) {
    public enum AppointmentEventType { CONFIRMED, CANCELLED, RESCHEDULED, EXPIRED }
}
