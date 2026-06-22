package co.com.hermes.calendar.payment.dev;

import co.com.hermes.calendar.payment.webhook.WebhookSignatureVerifier;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Simulador del proveedor de pago, SOLO bajo el perfil {@code local}. Reemplaza la página de checkout
 * del proveedor y permite "pagar": construye el webhook firmado y lo envía al propio servicio, igual
 * que haría la pasarela real. Así se ejercita el camino completo (firma + idempotencia + outbox).
 */
@RestController
@RequestMapping("/dev")
@Profile("local")
@Tag(name = "Dev payment simulator", description = "Simula la pasarela en local (no existe en dev/prod).")
public class DevPaymentController {

    private final WebhookSignatureVerifier verifier;
    private final ObjectMapper objectMapper;
    private final RestClient self;

    public DevPaymentController(WebhookSignatureVerifier verifier, ObjectMapper objectMapper,
                                @Value("${server.port:8084}") int port) {
        this.verifier = verifier;
        this.objectMapper = objectMapper;
        this.self = RestClient.create("http://127.0.0.1:" + port);
    }

    @GetMapping("/checkout/{providerReference}")
    @Operation(summary = "Página de checkout simulada")
    public Map<String, String> checkoutPage(@PathVariable String providerReference) {
        return Map.of(
                "providerReference", providerReference,
                "message", "Simulación de checkout. Haz POST a /dev/checkout/" + providerReference
                        + "/pay?outcome=PAID para confirmar (o outcome=FAILED).");
    }

    @PostMapping("/checkout/{providerReference}/pay")
    @Operation(summary = "Simula el pago disparando el webhook firmado de la pasarela")
    public Map<String, Object> pay(@PathVariable String providerReference,
                                   @RequestParam(defaultValue = "PAID") String outcome) {
        Map<String, String> event = new LinkedHashMap<>();
        event.put("eventId", "evt_" + UUID.randomUUID());
        event.put("providerReference", providerReference);
        event.put("status", outcome);

        byte[] body;
        try {
            body = objectMapper.writeValueAsBytes(event);
        } catch (Exception ex) {
            throw new IllegalStateException("Cannot serialize simulated event", ex);
        }
        String signature = verifier.sign(body);

        int status = self.post()
                .uri("/webhooks/fake")
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-Payment-Signature", signature)
                .body(body)
                .retrieve()
                .onStatus(s -> true, (req, res) -> { })
                .toBodilessEntity()
                .getStatusCode()
                .value();

        return Map.of("sentEvent", event, "webhookStatus", status);
    }
}
