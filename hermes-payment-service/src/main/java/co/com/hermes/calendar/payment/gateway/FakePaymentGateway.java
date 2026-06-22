package co.com.hermes.calendar.payment.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Pasarela simulada para el MVP. No cobra de verdad: genera una referencia y una URL de checkout que
 * apunta al simulador de pago local ({@code /dev/checkout/...}), desde donde se dispara el webhook
 * firmado tal como lo haría el proveedor real.
 */
@Component
public class FakePaymentGateway implements PaymentGatewayPort {

    static final String PROVIDER = "FAKE";

    private final String checkoutBaseUrl;

    public FakePaymentGateway(@Value("${hermes.payment.checkout-base-url:http://127.0.0.1:8084}") String checkoutBaseUrl) {
        this.checkoutBaseUrl = checkoutBaseUrl;
    }

    @Override
    public String provider() {
        return PROVIDER;
    }

    @Override
    public CheckoutSession createCheckout(CheckoutCommand command) {
        String reference = "fake_" + UUID.randomUUID();
        String checkoutUrl = checkoutBaseUrl + "/dev/checkout/" + reference;
        return new CheckoutSession(reference, checkoutUrl);
    }
}
