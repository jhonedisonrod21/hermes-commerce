package co.com.hermes.calendar.payment.gateway;

import co.com.hermes.calendar.payment.merchant.PaymentProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Resuelve el adaptador de pasarela según el proveedor configurado por el tenant. */
@Component
public class PaymentGateways {

    private final Map<PaymentProvider, PaymentGatewayPort> byProvider = new EnumMap<>(PaymentProvider.class);

    public PaymentGateways(List<PaymentGatewayPort> adapters) {
        adapters.forEach(adapter -> byProvider.put(adapter.provider(), adapter));
    }

    public PaymentGatewayPort forProvider(PaymentProvider provider) {
        PaymentGatewayPort gateway = byProvider.get(provider);
        if (gateway == null) {
            throw new ResponseStatusException(HttpStatus.NOT_IMPLEMENTED,
                    "Payment provider not supported yet: " + provider);
        }
        return gateway;
    }
}
