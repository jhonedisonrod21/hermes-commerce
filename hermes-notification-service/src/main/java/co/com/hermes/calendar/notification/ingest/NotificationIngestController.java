package co.com.hermes.calendar.notification.ingest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Ingesta interna de eventos que disparan notificaciones. La usan scheduling (eventos de cita) y
 * payment (recibo de pago). Protegida por la clave interna; el gateway bloquea /internal/** externo.
 */
@RestController
@RequestMapping("/internal/notifications")
@Tag(name = "Internal notifications", description = "Ingesta de eventos para notificar (uso interno).")
@SecurityRequirement(name = "hermes-internal-key")
public class NotificationIngestController {

    private static final String INTERNAL_KEY_HEADER = "X-Hermes-Internal-Key";

    private final NotificationIngestService ingest;
    private final String internalApiKey;

    public NotificationIngestController(NotificationIngestService ingest,
                                        @Value("${hermes.internal.api-key}") String internalApiKey) {
        this.ingest = ingest;
        this.internalApiKey = internalApiKey;
    }

    @PostMapping("/appointment-events")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Notifica un evento de cita (confirmada/cancelada/reprogramada)")
    public void appointmentEvent(
            @Parameter(name = INTERNAL_KEY_HEADER, in = ParameterIn.HEADER, required = true,
                    description = "Clave compartida para llamadas internas entre microservicios.")
            @RequestHeader(name = INTERNAL_KEY_HEADER, required = false) String apiKey,
            @Valid @RequestBody AppointmentEventRequest request
    ) {
        assertInternalKey(apiKey);
        ingest.handleAppointmentEvent(request);
    }

    @PostMapping("/payment-events")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Notifica un pago confirmado (recibo)")
    public void paymentEvent(
            @Parameter(name = INTERNAL_KEY_HEADER, in = ParameterIn.HEADER, required = true,
                    description = "Clave compartida para llamadas internas entre microservicios.")
            @RequestHeader(name = INTERNAL_KEY_HEADER, required = false) String apiKey,
            @Valid @RequestBody PaymentEventRequest request
    ) {
        assertInternalKey(apiKey);
        ingest.handlePaymentEvent(request);
    }

    @PostMapping("/password-reset")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Envía el correo de restablecimiento de contraseña")
    public void passwordReset(
            @Parameter(name = INTERNAL_KEY_HEADER, in = ParameterIn.HEADER, required = true,
                    description = "Clave compartida para llamadas internas entre microservicios.")
            @RequestHeader(name = INTERNAL_KEY_HEADER, required = false) String apiKey,
            @Valid @RequestBody PasswordResetEventRequest request
    ) {
        assertInternalKey(apiKey);
        ingest.handlePasswordReset(request);
    }

    private void assertInternalKey(String apiKey) {
        if (internalApiKey == null || internalApiKey.isBlank() || apiKey == null
                || !MessageDigest.isEqual(internalApiKey.getBytes(StandardCharsets.UTF_8), apiKey.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid internal key");
        }
    }
}
