package co.com.hermes.calendar.payment.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Emite el recibo de un pago al servicio de notificaciones (best-effort: un fallo de notification no
 * revierte el pago, solo se registra).
 */
@Component
public class NotificationClient {

    private static final Logger log = LoggerFactory.getLogger(NotificationClient.class);
    private static final String INTERNAL_KEY_HEADER = "X-Hermes-Internal-Key";

    private final RestClient notification;
    private final String internalApiKey;

    public NotificationClient(
            @Qualifier("hermesLoadBalancedRestClientBuilder") RestClient.Builder loadBalancedRestClientBuilder,
            @Value("${hermes.notification.base-url:http://hermes-notification-service}") String notificationBaseUrl,
            @Value("${hermes.internal.api-key}") String internalApiKey
    ) {
        this.notification = loadBalancedRestClientBuilder.baseUrl(notificationBaseUrl).build();
        this.internalApiKey = internalApiKey;
    }

    public void emitPaymentConfirmed(UUID paymentId, UUID customerUserId, BigDecimal amount, String currency,
                                     UUID appointmentId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("paymentId", paymentId);
        body.put("customerUserId", customerUserId);
        body.put("amount", amount);
        body.put("currency", currency);
        body.put("appointmentId", appointmentId);
        try {
            notification.post()
                    .uri("/internal/notifications/payment-events")
                    .header(INTERNAL_KEY_HEADER, internalApiKey)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RuntimeException ex) {
            log.warn("Could not notify payment {} receipt: {}", paymentId, ex.getMessage());
        }
    }
}
