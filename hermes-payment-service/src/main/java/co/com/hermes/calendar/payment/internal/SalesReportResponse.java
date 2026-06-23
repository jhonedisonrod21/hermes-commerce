package co.com.hermes.calendar.payment.internal;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/** Agregado de ventas (pagos cobrados) de un tenant en un periodo, para el informe de ventas. */
public record SalesReportResponse(
        UUID tenantId,
        OffsetDateTime from,
        OffsetDateTime to,
        String currency,
        BigDecimal totalAmount,
        int count,
        List<SalesLine> lines
) {
    /** Una línea del informe: un pago cobrado. */
    public record SalesLine(
            UUID paymentId,
            UUID appointmentId,
            OffsetDateTime date,
            BigDecimal amount,
            String currency,
            String status
    ) {
    }
}
