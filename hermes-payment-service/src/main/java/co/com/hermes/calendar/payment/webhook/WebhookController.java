package co.com.hermes.calendar.payment.webhook;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Recibe los webhooks de la pasarela. Es público (el proveedor no porta JWT): la autenticidad se
 * comprueba con la firma del proveedor sobre el cuerpo crudo, usando el secreto de eventos del tenant
 * dueño del pago (la verificación la hace el adaptador del proveedor dentro del servicio). El segmento
 * {@code {provider}} del path selecciona el adaptador (p. ej. {@code wompi}, {@code fake_pse}). Se
 * reenvían todas las cabeceras porque cada proveedor firma a su manera (Wompi usa {@code X-Event-Checksum},
 * el simulador {@code X-Payment-Signature}). El gateway publica /payment/webhooks/** y bloquea el resto.
 */
@RestController
@RequestMapping("/webhooks")
@Tag(name = "Payment webhooks", description = "Notificaciones de la pasarela (firmadas por tenant, idempotentes).")
@SecurityRequirement(name = "payment-signature")
public class WebhookController {

    private final PaymentWebhookService webhookService;

    public WebhookController(PaymentWebhookService webhookService) {
        this.webhookService = webhookService;
    }

    @PostMapping("/{provider}")
    @Operation(summary = "Recibe un evento de pago de la pasarela")
    public ResponseEntity<Void> receive(
            @Parameter(description = "Proveedor de pago emisor del evento.", example = "wompi")
            @PathVariable String provider,
            @RequestHeader Map<String, String> headers,
            @RequestBody byte[] rawBody
    ) {
        webhookService.handle(provider, rawBody, headers);
        return ResponseEntity.ok().build();
    }
}
