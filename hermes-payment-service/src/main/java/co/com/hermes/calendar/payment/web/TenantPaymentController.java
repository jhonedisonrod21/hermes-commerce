package co.com.hermes.calendar.payment.web;

import co.com.hermes.calendar.payment.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

/**
 * Pagos recibidos por el establecimiento. Tras el gateway: {@code /payment/me/payments}. Reservado al
 * TENANT_ADMIN; el tenant se toma del JWT, así un admin solo ve los pagos de su propio establecimiento.
 */
@RestController
@RequestMapping("/me/payments")
@PreAuthorize("hasRole('TENANT_ADMIN')")
@Tag(name = "Tenant payments", description = "Pagos recibidos por el establecimiento (solo TENANT_ADMIN).")
@SecurityRequirement(name = "bearer-jwt")
public class TenantPaymentController {

    private final PaymentService payments;

    public TenantPaymentController(PaymentService payments) {
        this.payments = payments;
    }

    @GetMapping
    @Operation(summary = "Lista los pagos recibidos por mi establecimiento")
    public Page<PaymentResponse> list(@AuthenticationPrincipal Jwt jwt, Pageable pageable) {
        return payments.listForTenant(callerTenant(jwt), pageable);
    }

    @GetMapping("/by-appointment/{appointmentId}")
    @Operation(summary = "Devuelve el cobro PAGADO de una cita de mi establecimiento (para el comprobante)")
    public PaymentResponse paidForAppointment(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID appointmentId) {
        return payments.paidForTenant(callerTenant(jwt), appointmentId);
    }

    private static UUID callerTenant(Jwt jwt) {
        String tenantId = jwt.getClaimAsString("tenant_id");
        if (tenantId == null || tenantId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tenant context in token");
        }
        try {
            return UUID.fromString(tenantId);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid tenant context");
        }
    }
}
