package co.com.hermes.calendar.payment.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

/**
 * Mensaje del outbox transaccional. Se escribe en la misma transacción que el cambio de estado del
 * pago; un relay lo entrega después con reintentos. El {@code payload} guarda el id de la cita.
 */
@Entity
@Table(name = "payment_outbox")
public class OutboxMessage {

    /** Tipo de evento: confirmar la cita asociada porque su pago se oficializó. */
    public static final String APPOINTMENT_CONFIRMED = "APPOINTMENT_CONFIRMED";

    @Id
    private UUID id;

    @Column(name = "aggregate_id", nullable = false)
    private UUID aggregateId;

    @Column(nullable = false, length = 40)
    private String type;

    @Column(nullable = false, length = 1000)
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OutboxStatus status;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "next_attempt_at", nullable = false)
    private OffsetDateTime nextAttemptAt;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    protected OutboxMessage() {
    }

    public static OutboxMessage of(UUID aggregateId, String type, String payload) {
        OutboxMessage message = new OutboxMessage();
        message.id = UUID.randomUUID();
        message.aggregateId = aggregateId;
        message.type = type;
        message.payload = payload;
        message.status = OutboxStatus.PENDING;
        message.attempts = 0;
        message.createdAt = OffsetDateTime.now(ZoneOffset.UTC);
        message.nextAttemptAt = message.createdAt;
        message.updatedAt = message.createdAt;
        return message;
    }

    public void markSent() {
        this.status = OutboxStatus.SENT;
        this.updatedAt = OffsetDateTime.now(ZoneOffset.UTC);
    }

    public void markDead() {
        this.status = OutboxStatus.DEAD;
        this.updatedAt = OffsetDateTime.now(ZoneOffset.UTC);
    }

    /** Programa el siguiente intento e incrementa el contador. */
    public void scheduleRetry(OffsetDateTime nextAttemptAt) {
        this.attempts += 1;
        this.nextAttemptAt = nextAttemptAt;
        this.updatedAt = OffsetDateTime.now(ZoneOffset.UTC);
    }

    public UUID getId() {
        return id;
    }

    public UUID getAggregateId() {
        return aggregateId;
    }

    public String getType() {
        return type;
    }

    public String getPayload() {
        return payload;
    }

    public OutboxStatus getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public OffsetDateTime getNextAttemptAt() {
        return nextAttemptAt;
    }
}
