# hermes-commerce — Cobros y mensajería

Servicios de **facturación y notificaciones**. Actualmente son *scaffolds*.

## Propósito
Agrupar los servicios transaccionales de comercio: cobros/facturación y el envío
de notificaciones.

## Servicios
| Servicio | Puerto | Responsabilidad (prevista) |
|----------|--------|----------------------------|
| hermes-payment-service | 8084 | Cobros y facturación |
| hermes-notification-service | 8085 | Notificaciones (mail / Quartz) |

## Consideraciones técnicas
- **Base de datos `HERMES_COMMERCE`** (MySQL).
- Resource servers JWT: validan el token de `hermes-security` vía gateway.
- **Estado actual:** scaffolds sin migraciones ni entidades. Al implementar:
  añadir entidades JPA + migraciones Flyway + overlay `{servicio}-dev.yml`.
- No depende de `hermes-shared`.

## Construir / correr
```bash
./gradlew build
```

## Stack
Java 25 · Gradle 9.5 · Spring Boot 4.0.6 / Spring Cloud 2025.1.1.
