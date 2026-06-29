package co.com.hermes.calendar.payment.service;

import co.com.hermes.calendar.payment.client.SchedulingClient;
import co.com.hermes.calendar.payment.model.OutboxMessage;
import co.com.hermes.calendar.payment.model.OutboxStatus;
import co.com.hermes.calendar.payment.repository.OutboxRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

/**
 * Relay del outbox: entrega los mensajes de confirmación a scheduling con reintentos y backoff
 * exponencial. Cada confirmación es idempotente en el destino, así que reintentar es seguro; al
 * agotar los intentos (o ante un rechazo definitivo) el mensaje pasa a DEAD para revisión manual.
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxRepository outbox;
    private final SchedulingClient scheduling;
    private final int maxAttempts;

    public OutboxRelay(OutboxRepository outbox, SchedulingClient scheduling,
                       @Value("${hermes.payment.outbox.max-attempts:8}") int maxAttempts) {
        this.outbox = outbox;
        this.scheduling = scheduling;
        this.maxAttempts = maxAttempts;
    }

    @Scheduled(
            fixedDelayString = "${hermes.payment.outbox.fixed-delay:10s}",
            initialDelayString = "${hermes.payment.outbox.initial-delay:15s}")
    @Transactional
    public void dispatch() {
        List<OutboxMessage> due = outbox.findTop100ByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAsc(
                OutboxStatus.PENDING, OffsetDateTime.now(ZoneOffset.UTC));
        for (OutboxMessage message : due) {
            dispatchOne(message);
        }
    }

    private void dispatchOne(OutboxMessage message) {
        if (!OutboxMessage.APPOINTMENT_CONFIRMED.equals(message.getType())) {
            log.warn("Unknown outbox type {} on message {}, marking DEAD", message.getType(), message.getId());
            message.markDead();
            outbox.save(message);
            return;
        }
        UUID appointmentId = UUID.fromString(message.getPayload());
        SchedulingClient.ConfirmOutcome outcome = scheduling.confirmAppointment(appointmentId);
        switch (outcome) {
            case CONFIRMED -> {
                message.markSent();
                log.info("Outbox {} delivered: appointment {} confirmed", message.getId(), appointmentId);
            }
            case NOT_CONFIRMABLE -> {
                message.markDead();
                log.error("Appointment {} not confirmable (e.g. expired); payment {} needs manual review/refund",
                        appointmentId, message.getAggregateId());
            }
            case RETRY -> {
                if (message.getAttempts() + 1 >= maxAttempts) {
                    message.markDead();
                    log.error("Outbox {} exhausted {} attempts confirming appointment {}; marked DEAD",
                            message.getId(), maxAttempts, appointmentId);
                } else {
                    message.scheduleRetry(OffsetDateTime.now(ZoneOffset.UTC).plusSeconds(backoffSeconds(message.getAttempts() + 1)));
                    log.warn("Outbox {} confirm retry #{} for appointment {}", message.getId(),
                            message.getAttempts(), appointmentId);
                }
            }
        }
        outbox.save(message);
    }

    /** Backoff exponencial acotado: 20s, 40s, 80s, … hasta 300s. */
    private long backoffSeconds(int attempt) {
        long seconds = (long) (10L * Math.pow(2, attempt));
        return Math.min(seconds, 300L);
    }
}
