package co.com.hermes.calendar.payment.gateway;

import co.com.hermes.calendar.payment.merchant.GatewayCredentials;
import co.com.hermes.calendar.payment.merchant.PaymentProvider;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pasarela <b>simulada estilo Wompi</b>, <b>solo para el perfil {@code local}</b>: en lugar de un
 * proveedor real, habla con el simulador de banco (contenedor Python) y redirige el checkout a este.
 * Usa las credenciales del tenant (cuenta propia) y le pasa el secreto de eventos para que el simulador
 * firme el webhook de confirmación como lo haría Wompi. En dev/prod aquí iría el adaptador real (Wompi).
 * El proveedor persistido sigue siendo {@link PaymentProvider#FAKE_PSE} (identificador estable en BD/UI).
 */
@Component
@Profile("local")
public class FakeWompiGateway implements PaymentGatewayPort {

    private final RestClient gateway;

    public FakeWompiGateway(RestClient.Builder restClientBuilder,
                            @Value("${hermes.payment.wompi.base-url}") String gatewayBaseUrl) {
        this.gateway = restClientBuilder.baseUrl(gatewayBaseUrl).build();
    }

    @Override
    public PaymentProvider provider() {
        return PaymentProvider.FAKE_PSE;
    }

    @Override
    public List<FinancialInstitution> listBanks(GatewayCredentials credentials) {
        FinancialInstitution[] banks = gateway.get()
                .uri("/pse/financial_institutions")
                .retrieve()
                .body(FinancialInstitution[].class);
        return banks == null ? List.of() : List.of(banks);
    }

    @Override
    public CheckoutSession createCheckout(PseCheckoutCommand command, GatewayCredentials credentials) {
        Map<String, Object> payer = new LinkedHashMap<>();
        if (command.payer() != null) {
            payer.put("legalType", command.payer().legalType());
            payer.put("documentType", command.payer().documentType());
            payer.put("documentNumber", command.payer().documentNumber());
            payer.put("fullName", command.payer().fullName());
            payer.put("email", command.payer().email());
            payer.put("phone", command.payer().phone());
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("amount", command.amount());
        body.put("currency", command.currency());
        body.put("financialInstitutionCode", command.financialInstitutionCode());
        body.put("reference", command.paymentId());
        body.put("merchantAccount", credentials.merchantAccount());
        // El simulador firma el webhook con el secreto del tenant, como haría el proveedor real.
        body.put("eventsSecret", credentials.eventsSecret());
        body.put("returnUrl", command.returnUrl());
        body.put("payer", payer);

        SimTransaction tx = gateway.post()
                .uri("/pse/transactions")
                .body(body)
                .retrieve()
                .body(SimTransaction.class);
        if (tx == null || tx.id() == null) {
            throw new IllegalStateException("Wompi gateway did not return a transaction");
        }
        return new CheckoutSession(tx.id(), tx.redirectUrl());
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record SimTransaction(String id, String status, String redirectUrl) {
    }
}
