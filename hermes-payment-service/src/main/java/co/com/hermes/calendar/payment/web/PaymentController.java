package co.com.hermes.calendar.payment.web;

import co.com.hermes.calendar.payment.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

/**
 * Pago de citas por el cliente. Tras el gateway: {@code /payment/...}. Accesible a cualquier usuario
 * autenticado (incluido GUEST_USER); el servicio verifica que el pago/cita sean del llamante.
 */
@RestController
@Tag(name = "Payments", description = "Checkout y consulta de pagos de citas (cliente).")
@SecurityRequirement(name = "bearer-jwt")
public class PaymentController {

    private final PaymentService payments;

    public PaymentController(PaymentService payments) {
        this.payments = payments;
    }

    @PostMapping("/checkout")
    @Operation(summary = "Abre el cobro de una cita pendiente de pago")
    public CheckoutResponse checkout(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CheckoutRequest request) {
        return payments.startCheckout(callerUserId(jwt), request.appointmentId());
    }

    @GetMapping("/payments/{id}")
    @Operation(summary = "Consulta el estado de un pago propio")
    public PaymentResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return payments.getForCustomer(id, callerUserId(jwt));
    }

    /** Usuario del llamante, del token (claim user_id, con fallback a sub). */
    private static UUID callerUserId(Jwt jwt) {
        String userId = jwt.getClaimAsString("user_id");
        if (userId == null || userId.isBlank()) {
            userId = jwt.getSubject();
        }
        try {
            return UUID.fromString(userId);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid user identity");
        }
    }
}
