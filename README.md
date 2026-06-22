# hermes-commerce — Cobros y mensajería

Servicios transaccionales de comercio: **cobros** (pasarela externa asíncrona) y
**notificaciones** (email + SMS, con recordatorios).

## Servicios
| Servicio | Puerto | Responsabilidad |
|----------|--------|-----------------|
| hermes-payment-service | 8084 | Cobro de citas vía pasarela externa: checkout, webhook firmado e idempotente, propagación (outbox) hacia scheduling y expiración de reservas sin pagar |
| hermes-notification-service | 8085 | Cola de avisos por email (Thymeleaf → SMTP) y SMS, con recordatorios (24h y 1h) y reintentos; despacho con Quartz |

### payment-service — flujo de pago
1. El cliente reserva un servicio de pago en línea → la cita queda `PENDING_PAYMENT` (scheduling).
2. `POST /payment/checkout {appointmentId}` → lee la cita por el endpoint interno de scheduling
   (importe y dueño del servidor, nunca del cliente), crea el pago vía `PaymentGatewayPort`
   (`FakePaymentGateway` en el MVP) y devuelve la `checkoutUrl`.
3. La pasarela confirma con `POST /payment/webhooks/{provider}` (firma **HMAC-SHA256** +
   idempotencia por `eventId`) → marca `PAID` y escribe un mensaje de **outbox**.
4. El **relay** (`@Scheduled`) entrega el outbox a `POST /internal/appointments/{id}/confirm` de
   scheduling; emite además el recibo a notification.
- Simulador local: `POST /dev/checkout/{ref}/pay?outcome=PAID` (solo perfil `local`).

### notification-service — avisos
- **Ingesta interna** (la usan scheduling y payment): `POST /internal/notifications/appointment-events`
  y `/payment-events`. Resuelve el contacto en identity y hace fan-out: email inmediato + recordatorios
  SMS programados. Cancelar/reprogramar retira los recordatorios pendientes.
- **Despacho**: un job Quartz toma lo vencido con `FOR UPDATE SKIP LOCKED` (seguro multi-instancia) y
  reintenta hasta 3 veces con backoff.
- **Email** en local: contenedor [Mailpit](../hermes-containers/mailpit) (SMTP `localhost:1025`, UI `:8025`).

## Consideraciones técnicas
- **Base de datos `HERMES_COMMERCE`** (MySQL), una por contexto; migraciones Flyway por servicio.
- Resource servers JWT: validan el token de `hermes-security` vía gateway.
- Endpoints `/internal/**` y webhooks: el gateway bloquea `/*/internal/**` y publica solo
  `/payment/webhooks/**`; la autenticidad la dan la clave interna y la firma HMAC.
- Secretos con *fail-fast* (sin default fuera de `application-local.yml`): `hermes.payment.webhook-secret`.
- No depende de `hermes-shared`.

## Construir / correr
```bash
./gradlew build
```

## Stack
Java 25 · Gradle 9.5 · Spring Boot 4.0.6 / Spring Cloud 2025.1.1.
