package co.com.hermes.calendar.payment.web;

import co.com.hermes.calendar.payment.gateway.AcceptanceInfo;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Enlaces (PDF) a los contratos que el usuario debe leer y aceptar antes de pagar. Solo se exponen los
 * <b>permalinks</b>: los tokens de aceptación se manejan en el servidor al crear la transacción, no viajan
 * al cliente. Ambos {@code null} si el proveedor no exige aceptación.
 */
@Schema(description = "Contratos a aceptar antes de pagar (PDF del proveedor).")
public record PaymentAcceptanceResponse(
        @Schema(description = "URL del PDF de términos y condiciones / política de uso.") String termsUrl,
        @Schema(description = "URL del PDF de autorización de tratamiento de datos personales.") String personalDataUrl
) {
    public static PaymentAcceptanceResponse from(AcceptanceInfo info) {
        return new PaymentAcceptanceResponse(info.acceptancePermalink(), info.personalDataAuthPermalink());
    }
}
