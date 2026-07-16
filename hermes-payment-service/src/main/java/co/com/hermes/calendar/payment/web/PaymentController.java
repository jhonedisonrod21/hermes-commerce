package co.com.hermes.calendar.payment.web;

import co.com.hermes.calendar.payment.gateway.FinancialInstitution;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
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

    @GetMapping("/banks")
    @Operation(summary = "Lista los bancos PSE disponibles para pagar una cita")
    public List<FinancialInstitution> banks(@AuthenticationPrincipal Jwt jwt, @RequestParam UUID appointmentId) {
        return payments.listBanks(callerUserId(jwt), appointmentId);
    }

    @GetMapping("/acceptance")
    @Operation(summary = "Contratos que el usuario debe aceptar antes de pagar (PDF del proveedor)")
    public PaymentAcceptanceResponse acceptance(@AuthenticationPrincipal Jwt jwt, @RequestParam UUID appointmentId) {
        return payments.acceptanceInfo(callerUserId(jwt), appointmentId);
    }

    @PostMapping("/checkout")
    @Operation(summary = "Abre el cobro PSE de una cita (banco + datos del pagador)")
    public CheckoutResponse checkout(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CheckoutRequest request) {
        return payments.startCheckout(callerUserId(jwt), request);
    }

    @GetMapping("/payments")
    @Operation(summary = "Lista mis pagos")
    public org.springframework.data.domain.Page<PaymentResponse> myPayments(
            @AuthenticationPrincipal Jwt jwt, org.springframework.data.domain.Pageable pageable) {
        return payments.listForCustomer(callerUserId(jwt), pageable);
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
        } catch (IllegalArgumentException _) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid user identity");
        }
    }
}
