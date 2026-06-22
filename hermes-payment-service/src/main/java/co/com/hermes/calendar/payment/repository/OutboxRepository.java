package co.com.hermes.calendar.payment.repository;

import co.com.hermes.calendar.payment.model.OutboxMessage;
import co.com.hermes.calendar.payment.model.OutboxStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public interface OutboxRepository extends JpaRepository<OutboxMessage, UUID> {

    /** Mensajes listos para entregar (pendientes y con el intento ya vencido), del más antiguo al más nuevo. */
    List<OutboxMessage> findTop100ByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAsc(
            OutboxStatus status, OffsetDateTime now);
}
