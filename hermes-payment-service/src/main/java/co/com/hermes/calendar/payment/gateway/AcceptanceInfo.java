package co.com.hermes.calendar.payment.gateway;

/**
 * Contratos que el usuario debe aceptar antes de pagar, según el proveedor. Wompi entrega dos:
 * los términos/política de uso ({@code presigned_acceptance}) y la autorización de tratamiento de
 * datos personales ({@code presigned_personal_data_auth}). Cada uno trae un <b>token</b> (JWT que se
 * envía en la creación de la transacción) y un <b>permalink</b> (PDF que se muestra al usuario). Los
 * proveedores que no exijan aceptación (p. ej. el simulador) devuelven todo {@code null}.
 */
public record AcceptanceInfo(
        String acceptanceToken,
        String acceptancePermalink,
        String personalDataAuthToken,
        String personalDataAuthPermalink
) {
    /** Ninguna aceptación requerida (proveedor sin contratos, p. ej. el simulador). */
    public static AcceptanceInfo none() {
        return new AcceptanceInfo(null, null, null, null);
    }

    /** True si el proveedor exige que el usuario acepte contratos antes de pagar. */
    public boolean required() {
        return acceptanceToken != null;
    }
}
