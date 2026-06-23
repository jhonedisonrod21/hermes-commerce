package co.com.hermes.calendar.payment.webhook;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Recibe los webhooks de la pasarela. Es público (el proveedor no porta JWT): la autenticidad se
 * comprueba con la firma HMAC sobre el cuerpo crudo, usando el secreto del tenant dueño del pago
 * (verificación dentro del servicio). El gateway publica /payment/webhooks/** y bloquea el resto.
 */
@RestController
@RequestMapping("/webhooks")
@Tag(name = "Payment webhooks", description = "Notificaciones de la pasarela (firmadas por tenant, idempotentes).")
@SecurityRequirement(name = "payment-signature")
public class WebhookController {

    private static final String SIGNATURE_HEADER = "X-Payment-Signature";

    private final PaymentWebhookService webhookService;

    public WebhookController(PaymentWebhookService webhookService) {
        this.webhookService = webhookService;
    }

    @PostMapping("/{provider}")
    @Operation(summary = "Recibe un evento de pago de la pasarela")
    public ResponseEntity<Void> receive(
            @Parameter(description = "Proveedor de pago emisor del evento.", example = "fake_pse")
            @PathVariable String provider,
            @Parameter(name = SIGNATURE_HEADER, in = ParameterIn.HEADER, required = true,
                    description = "Firma HMAC-SHA256 (hex) del cuerpo crudo con el secreto de eventos del tenant.")
            @RequestHeader(name = SIGNATURE_HEADER, required = false) String signature,
            @RequestBody byte[] rawBody
    ) {
        webhookService.handle(provider, rawBody, signature);
        return ResponseEntity.ok().build();
    }
}
