package co.com.hermes.calendar.payment.client;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Optional;
import java.util.UUID;

/** Acceso al servicio de scheduling por sus endpoints internos (clave compartida). */
@Component
public class SchedulingClient {

    private static final String INTERNAL_KEY_HEADER = "X-Hermes-Internal-Key";

    /** Resultado de pedir a scheduling que confirme la cita. */
    public enum ConfirmOutcome {
        /** Confirmada (o ya lo estaba): el mensaje del outbox puede marcarse como entregado. */
        CONFIRMED,
        /** La cita ya no admite confirmación (p. ej. expirada): desistir, no reintentar. */
        NOT_CONFIRMABLE,
        /** Fallo transitorio (red, 5xx): reintentar más tarde. */
        RETRY
    }

    private final RestClient scheduling;
    private final String internalApiKey;

    public SchedulingClient(
            @Qualifier("hermesLoadBalancedRestClientBuilder") RestClient.Builder loadBalancedRestClientBuilder,
            @Value("${hermes.scheduling.base-url:http://hermes-scheduling-service}") String schedulingBaseUrl,
            @Value("${hermes.internal.api-key}") String internalApiKey
    ) {
        this.scheduling = loadBalancedRestClientBuilder.baseUrl(schedulingBaseUrl).build();
        this.internalApiKey = internalApiKey;
    }

    /** Cita por id, o vacío si no existe (404). */
    public Optional<AppointmentView> findAppointment(UUID appointmentId) {
        AppointmentView view = scheduling.get()
                .uri("/internal/appointments/{id}", appointmentId)
                .header(INTERNAL_KEY_HEADER, internalApiKey)
                .retrieve()
                .onStatus(status -> status.value() == HttpStatus.NOT_FOUND.value(), (request, response) -> { })
                .body(AppointmentView.class);
        return Optional.ofNullable(view);
    }

    /** Pide confirmar la cita tras oficializarse el pago. Traduce el HTTP status a una decisión de reintento. */
    public ConfirmOutcome confirmAppointment(UUID appointmentId) {
        try {
            HttpStatusCode status = scheduling.post()
                    .uri("/internal/appointments/{id}/confirm", appointmentId)
                    .header(INTERNAL_KEY_HEADER, internalApiKey)
                    .retrieve()
                    .onStatus(s -> true, (request, response) -> { }) // no lanzar: inspeccionamos el código
                    .toBodilessEntity()
                    .getStatusCode();
            if (status.is2xxSuccessful()) {
                return ConfirmOutcome.CONFIRMED;
            }
            if (status.value() == HttpStatus.CONFLICT.value()) {
                return ConfirmOutcome.NOT_CONFIRMABLE;
            }
            return ConfirmOutcome.RETRY;
        } catch (RuntimeException ex) {
            // Red caída, servicio no disponible en Eureka, timeout: reintentar.
            return ConfirmOutcome.RETRY;
        }
    }
}
