-- Configuración de cobro por tenant (Modelo A: cada tenant cobra a su propia cuenta del proveedor).
-- Las credenciales sensibles (clave privada y secreto de webhook) se guardan CIFRADAS (AES-256-GCM);
-- la clave pública y la cuenta no son secretas. Solo el TENANT_ADMIN del tenant gestiona su config.
CREATE TABLE IF NOT EXISTS tenant_payment_config (
    id CHAR(36) PRIMARY KEY,
    tenant_id CHAR(36) NOT NULL,
    provider VARCHAR(30) NOT NULL,                 -- FAKE_PSE | WOMPI | PAYU
    merchant_account VARCHAR(120),                  -- identificador de la cuenta del tenant en el proveedor
    public_key VARCHAR(255),                        -- no secreta
    private_key_enc VARCHAR(1024),                  -- cifrada
    events_secret_enc VARCHAR(1024),                -- cifrada (secreto de firma del webhook del proveedor)
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6),
    UNIQUE KEY uq_tenant_payment_config_tenant (tenant_id)
);
