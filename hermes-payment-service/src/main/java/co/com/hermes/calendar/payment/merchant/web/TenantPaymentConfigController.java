package co.com.hermes.calendar.payment.merchant.web;

import co.com.hermes.calendar.payment.merchant.TenantPaymentConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

/**
 * Perfil de cobro del tenant. Tras el gateway: {@code /payment/me/payment-config}. Reservado
 * <b>únicamente al TENANT_ADMIN</b> (un SYSTEM_ADMIN no gestiona credenciales financieras de un tenant).
 * El tenant se toma del JWT, por lo que un admin solo puede configurar el suyo.
 */
@RestController
@RequestMapping("/me/payment-config")
@PreAuthorize("hasRole('TENANT_ADMIN')")
@Tag(name = "Tenant payment config", description = "Perfil de cobro por tenant (solo TENANT_ADMIN).")
@SecurityRequirement(name = "bearer-jwt")
public class TenantPaymentConfigController {

    private final TenantPaymentConfigService service;

    public TenantPaymentConfigController(TenantPaymentConfigService service) {
        this.service = service;
    }

    @PutMapping
    @Operation(summary = "Crea o actualiza el perfil de cobro del tenant")
    public TenantPaymentConfigResponse upsert(@AuthenticationPrincipal Jwt jwt,
                                              @Valid @RequestBody TenantPaymentConfigRequest request) {
        return service.upsert(callerTenant(jwt), request);
    }

    @GetMapping
    @Operation(summary = "Consulta el perfil de cobro del tenant (sin secretos)")
    public TenantPaymentConfigResponse get(@AuthenticationPrincipal Jwt jwt) {
        return service.get(callerTenant(jwt));
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Elimina el perfil de cobro del tenant")
    public void delete(@AuthenticationPrincipal Jwt jwt) {
        service.delete(callerTenant(jwt));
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
