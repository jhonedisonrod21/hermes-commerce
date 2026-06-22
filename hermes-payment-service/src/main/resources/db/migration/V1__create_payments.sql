-- Registro de pagos de citas. El importe y el dueño provienen de la cita (scheduling), no del cliente.
-- La confirmación del pago es asíncrona: la oficializa el proveedor externo vía webhook.
CREATE TABLE IF NOT EXISTS payments (
    id CHAR(36) PRIMARY KEY,
    appointment_id CHAR(36) NOT NULL,
    tenant_id CHAR(36) NOT NULL,
    customer_user_id CHAR(36) NOT NULL,
    amount DECIMAL(12,2) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    status VARCHAR(20) NOT NULL,
    provider VARCHAR(40) NOT NULL,
    provider_reference VARCHAR(120),
    checkout_url VARCHAR(512),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6),
    -- Un único pago "vivo" (PENDING/PAID) por cita: impide cobrar dos veces la misma reserva.
    -- Tras un FAILED/EXPIRED la clave queda NULL y el cliente puede reintentar el cobro.
    active_payment_key CHAR(36) GENERATED ALWAYS AS (
        CASE WHEN status IN ('PENDING','PAID') THEN appointment_id END) STORED,
    UNIQUE KEY uq_payments_active (active_payment_key),
    -- La referencia del proveedor identifica la sesión/cobro; única para casar el webhook.
    UNIQUE KEY uq_payments_provider_ref (provider_reference)
);

CREATE INDEX idx_payments_appointment ON payments (appointment_id);
CREATE INDEX idx_payments_tenant ON payments (tenant_id);

-- Idempotencia del webhook: cada entrega trae un eventId; si ya se procesó, se ignora.
CREATE TABLE IF NOT EXISTS processed_webhook_events (
    event_id VARCHAR(120) PRIMARY KEY,
    provider VARCHAR(40) NOT NULL,
    processed_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);

-- Outbox transaccional: al marcar un pago PAID se escribe aquí en la misma transacción un mensaje
-- de "confirmar cita". Un relay lo entrega a scheduling con reintentos, desacoplando ambos servicios.
CREATE TABLE IF NOT EXISTS payment_outbox (
    id CHAR(36) PRIMARY KEY,
    aggregate_id CHAR(36) NOT NULL,
    type VARCHAR(40) NOT NULL,
    payload VARCHAR(1000) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    attempts INT NOT NULL DEFAULT 0,
    next_attempt_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6)
);

CREATE INDEX idx_outbox_dispatch ON payment_outbox (status, next_attempt_at);
