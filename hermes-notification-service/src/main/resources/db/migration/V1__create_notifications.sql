-- Cola unificada de notificaciones (avisos inmediatos y recordatorios programados). Un poller (Quartz)
-- toma las filas vencidas (send_at <= ahora) y las envía por su canal, con reintentos.
CREATE TABLE IF NOT EXISTS notifications (
    id CHAR(36) PRIMARY KEY,
    channel VARCHAR(10) NOT NULL,                 -- EMAIL | SMS
    recipient VARCHAR(254) NOT NULL,              -- email o teléfono según el canal
    type VARCHAR(40) NOT NULL,                     -- APPOINTMENT_CONFIRMED, ..._REMINDER, PAYMENT_CONFIRMED
    subject VARCHAR(200),                          -- asunto (solo email)
    body VARCHAR(8000) NOT NULL,                   -- contenido ya renderizado
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING', -- PENDING | PROCESSING | SENT | FAILED | CANCELLED
    attempts INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 3,
    send_at DATETIME(6) NOT NULL,
    last_error VARCHAR(500),
    appointment_id CHAR(36),                       -- permite cancelar los recordatorios de una cita
    dedupe_key VARCHAR(160),                        -- evita duplicar el mismo aviso (idempotencia)
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6),
    UNIQUE KEY uq_notifications_dedupe (dedupe_key)
);

CREATE INDEX idx_notifications_due ON notifications (status, send_at);
CREATE INDEX idx_notifications_appointment ON notifications (appointment_id);
