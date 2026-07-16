package co.com.hermes.calendar.payment.merchant.web;

import co.com.hermes.calendar.payment.merchant.PaymentProvider;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Datos para configurar el perfil de cobro del tenant. {@code privateKey} y {@code eventsSecret} son
 * de solo escritura: si se omiten en una actualización, se conserva el valor cifrado existente.
 */
@Schema(description = "Perfil de cobro del tenant (Modelo A: cuenta propia del tenant en el proveedor).")
public record TenantPaymentConfigRequest(
        @NotNull PaymentProvider provider,
        @Size(max = 120) @Schema(example = "merchant_acme_123") String merchantAccount,
        @Size(max = 255) @Schema(description = "Clave pública del proveedor (no secreta).") String publicKey,
        @Size(max = 512) @Schema(description = "Clave privada (se guarda cifrada).", accessMode = Schema.AccessMode.WRITE_ONLY) String privateKey,
        @Size(max = 512) @Schema(description = "Secreto de eventos: valida la firma del webhook entrante (se guarda cifrado).", accessMode = Schema.AccessMode.WRITE_ONLY) String eventsSecret,
        @Size(max = 512) @Schema(description = "Secreto de integridad: firma el checkout ante el proveedor (Wompi). Se guarda cifrado.", accessMode = Schema.AccessMode.WRITE_ONLY) String integritySecret,
        @Schema(description = "Si el cobro está activo para el tenant.", example = "true") Boolean enabled
) {
}
