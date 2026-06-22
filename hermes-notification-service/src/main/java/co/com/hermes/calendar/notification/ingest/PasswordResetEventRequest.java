package co.com.hermes.calendar.notification.ingest;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Evento de solicitud de restablecimiento de contraseña. Lo emite identity, que ya generó el token y
 * armó la URL de reseteo; notification solo entrega el correo (no ve el token en claro más allá de la URL).
 */
@Schema(description = "Solicitud de envío del correo de restablecimiento de contraseña.")
public record PasswordResetEventRequest(
        @NotBlank @Email String email,
        @Schema(description = "Nombre a saludar (opcional).") String displayName,
        @NotBlank @Schema(description = "URL de restablecimiento con el token.", example = "https://app/reset-password?token=...") String resetUrl,
        @NotNull @Schema(description = "Minutos de validez del enlace.", example = "30") Integer expiresMinutes
) {
}
