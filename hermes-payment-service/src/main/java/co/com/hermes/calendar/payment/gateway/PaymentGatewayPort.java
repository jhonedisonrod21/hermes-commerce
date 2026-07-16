package co.com.hermes.calendar.payment.gateway;

import co.com.hermes.calendar.payment.merchant.GatewayCredentials;
import co.com.hermes.calendar.payment.merchant.PaymentProvider;
import co.com.hermes.calendar.payment.webhook.WebhookEvent;

import java.util.List;
import java.util.Map;

/**
 * Puerto hacia la pasarela de pago PSE. Aísla el dominio del proveedor concreto y se invoca con las
 * <b>credenciales del tenant</b> (modelo "cuenta propia"): cada cobro usa la cuenta del tenant dueño
 * del servicio, con las llaves/secretos que su administrador configuró. En el perfil {@code local} lo
 * implementa {@link FakeWompiGateway} (simulador); en {@code dev}/{@code prod}, el adaptador real Wompi.
 *
 * <p>El adaptador posee TODO el protocolo del proveedor: no solo el checkout, también el formato y la
 * firma de sus webhooks (por eso {@link #parseWebhook} y {@link #verifyWebhook} viven aquí).
 */
public interface PaymentGatewayPort {

    /** Proveedor que respalda este adaptador. */
    PaymentProvider provider();

    /** Bancos disponibles para PSE en la cuenta del tenant. */
    List<FinancialInstitution> listBanks(GatewayCredentials credentials);

    /** Contratos a aceptar (tokens + permalinks) antes de pagar; {@link AcceptanceInfo#none()} si no aplica. */
    AcceptanceInfo acceptance(GatewayCredentials credentials);

    /** Abre la transacción PSE y devuelve su referencia y la URL de redirección al banco. */
    CheckoutSession createCheckout(PseCheckoutCommand command, GatewayCredentials credentials);

    /** Normaliza el cuerpo crudo del webhook del proveedor al evento de dominio. */
    WebhookEvent parseWebhook(byte[] rawBody);

    /** Verifica la autenticidad del webhook con el secreto de eventos del tenant (esquema del proveedor). */
    boolean verifyWebhook(byte[] rawBody, Map<String, String> headers, String eventsSecret);
}
