package co.com.hermes.calendar.payment.gateway;

import co.com.hermes.calendar.payment.merchant.GatewayCredentials;
import co.com.hermes.calendar.payment.merchant.PaymentProvider;

import java.util.List;

/**
 * Puerto hacia la pasarela de pago PSE. Aísla el dominio del proveedor concreto y se invoca con las
 * <b>credenciales del tenant</b> (modelo "cuenta propia"): cada cobro usa la cuenta del tenant dueño
 * del servicio. En desarrollo lo implementa {@link FakePseGateway}; en producción Wompi/PayU.
 */
public interface PaymentGatewayPort {

    /** Proveedor que respalda este adaptador. */
    PaymentProvider provider();

    /** Bancos disponibles para PSE en la cuenta del tenant. */
    List<FinancialInstitution> listBanks(GatewayCredentials credentials);

    /** Abre la transacción PSE y devuelve su referencia y la URL de redirección al banco. */
    CheckoutSession createCheckout(PseCheckoutCommand command, GatewayCredentials credentials);
}
