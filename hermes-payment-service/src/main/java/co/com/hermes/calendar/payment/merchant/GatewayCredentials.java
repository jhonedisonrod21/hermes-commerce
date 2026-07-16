package co.com.hermes.calendar.payment.merchant;

/** Credenciales de cobro del tenant ya descifradas, para usarlas contra el proveedor. No persistir. */
public record GatewayCredentials(
        PaymentProvider provider,
        String merchantAccount,
        String publicKey,
        String privateKey,
        String eventsSecret,
        String integritySecret
) {
}
