-- Wompi (y pasarelas similares) usan un segundo secreto además del de eventos: el "secreto de
-- integridad", con el que se firma el checkout (SHA256 de reference + amount_in_cents + currency +
-- integrity_secret) para impedir manipulación del monto/referencia. Se guarda CIFRADO, igual que el
-- resto de credenciales sensibles. Nulo para proveedores que no lo usen (p. ej. el simulador FAKE_PSE).
ALTER TABLE tenant_payment_config
    ADD COLUMN integrity_secret_enc VARCHAR(1024) AFTER events_secret_enc;
