package co.com.hermes.calendar.payment.webhook;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Recibe los webhooks de la pasarela. Es público (el proveedor no porta JWT): la autenticidad se
 * comprueba con la firma HMAC sobre el cuerpo crudo. El gateway publica /payment/webhooks/** y bloquea
 * el resto de /payment para el exterior.
 */
@RestController
@RequestMapping("/webhooks")
@Tag(name = "Payment webhooks", description = "Notificaciones de la pasarela (firmadas, idempotentes).")
@SecurityRequirement(name = "payment-signature")
public class WebhookController {

    private static final String SIGNATURE_HEADER = "X-Payment-Signature";

    private final WebhookSignatureVerifier verifier;
    private final PaymentWebhookService webhookService;
    private final ObjectMapper objectMapper;

    public WebhookController(WebhookSignatureVerifier verifier, PaymentWebhookService webhookService,
                            ObjectMapper objectMapper) {
        this.verifier = verifier;
        this.webhookService = webhookService;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/{provider}")
    @Operation(summary = "Recibe un evento de pago de la pasarela")
    public ResponseEntity<Void> receive(
            @Parameter(description = "Proveedor de pago emisor del evento.", example = "fake")
            @PathVariable String provider,
            @Parameter(name = SIGNATURE_HEADER, in = ParameterIn.HEADER, required = true,
                    description = "Firma HMAC-SHA256 (hex) del cuerpo crudo con el secreto compartido.")
            @RequestHeader(name = SIGNATURE_HEADER, required = false) String signature,
            @RequestBody byte[] rawBody
    ) {
        if (!verifier.isValid(rawBody, signature)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid webhook signature");
        }
        WebhookEvent event;
        try {
            event = objectMapper.readValue(rawBody, WebhookEvent.class);
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Malformed webhook payload");
        }
        webhookService.handle(provider, event);
        return ResponseEntity.ok().build();
    }
}
