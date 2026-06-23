package co.com.hermes.calendar.payment.merchant;

/** Proveedor de cobro configurado por el tenant. FAKE_PSE simula el flujo PSE para desarrollo. */
public enum PaymentProvider {
    FAKE_PSE,
    WOMPI,
    PAYU
}
