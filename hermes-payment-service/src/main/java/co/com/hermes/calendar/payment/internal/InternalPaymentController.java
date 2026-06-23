package co.com.hermes.calendar.payment.internal;

import co.com.hermes.calendar.payment.model.Payment;
import co.com.hermes.calendar.payment.model.PaymentStatus;
import co.com.hermes.calendar.payment.repository.PaymentRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Acceso interno a los pagos para el servicio de reportes: detalle de un pago (comprobante) y agregado
 * de ventas de un tenant (informe de ventas). Protegido por la clave interna compartida; el gateway
 * bloquea /internal/** desde el exterior.
 */
@RestController
@RequestMapping("/internal/payments")
@Tag(name = "Internal payments", description = "Lectura interna de pagos para reportes.")
@SecurityRequirement(name = "hermes-internal-key")
public class InternalPaymentController {

    private static final String INTERNAL_KEY_HEADER = "X-Hermes-Internal-Key";

    private final PaymentRepository payments;
    private final String internalApiKey;

    public InternalPaymentController(PaymentRepository payments,
                                     @Value("${hermes.internal.api-key}") String internalApiKey) {
        this.payments = payments;
        this.internalApiKey = internalApiKey;
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalle de un pago (uso interno)")
    public PaymentDetailResponse get(
            @Parameter(name = INTERNAL_KEY_HEADER, in = ParameterIn.HEADER, required = true)
            @RequestHeader(name = INTERNAL_KEY_HEADER, required = false) String apiKey,
            @PathVariable UUID id
    ) {
        assertInternalKey(apiKey);
        return payments.findById(id)
                .map(PaymentDetailResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found"));
    }

    @GetMapping("/sales")
    @Operation(summary = "Agregado de ventas cobradas de un tenant en un periodo (uso interno)")
    public SalesReportResponse sales(
            @Parameter(name = INTERNAL_KEY_HEADER, in = ParameterIn.HEADER, required = true)
            @RequestHeader(name = INTERNAL_KEY_HEADER, required = false) String apiKey,
            @RequestParam UUID tenantId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime to
    ) {
        assertInternalKey(apiKey);
        List<Payment> paid = payments
                .findByTenantIdAndStatusAndCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtAsc(
                        tenantId, PaymentStatus.PAID, from, to);
        List<SalesReportResponse.SalesLine> lines = paid.stream()
                .map(p -> new SalesReportResponse.SalesLine(
                        p.getId(), p.getAppointmentId(), p.getCreatedAt(), p.getAmount(),
                        p.getCurrency(), p.getStatus().name()))
                .toList();
        BigDecimal total = paid.stream().map(Payment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        String currency = paid.isEmpty() ? "COP" : paid.getFirst().getCurrency();
        return new SalesReportResponse(tenantId, from, to, currency, total, paid.size(), lines);
    }

    private void assertInternalKey(String apiKey) {
        if (internalApiKey == null || internalApiKey.isBlank() || apiKey == null
                || !MessageDigest.isEqual(internalApiKey.getBytes(StandardCharsets.UTF_8), apiKey.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid internal key");
        }
    }
}
