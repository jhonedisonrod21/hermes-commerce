package co.com.hermes.calendar.payment.gateway;

/**
 * Puerto hacia la pasarela de pago externa. Aísla el dominio del proveedor concreto: en el MVP lo
 * implementa {@link FakePaymentGateway}; en producción una pasarela real (Stripe, MercadoPago…).
 */
public interface PaymentGatewayPort {

    /** Nombre del proveedor que respalda este puerto (se guarda en el pago y casa el webhook). */
    String provider();

    /** Abre una sesión de cobro y devuelve su referencia y la URL de pago. */
    CheckoutSession createCheckout(CheckoutCommand command);
}
