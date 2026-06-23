package co.com.hermes.calendar.payment.webhook;

import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Firma y verifica los webhooks de pago con HMAC-SHA256 sobre el cuerpo crudo. Es <b>stateless</b>: el
 * secreto se pasa en cada llamada porque es <b>propio de cada tenant</b> (cuenta del proveedor del
 * tenant). La verificación es en tiempo constante (sin fuga por temporización).
 */
@Component
public class WebhookSignatureVerifier {

    private static final String ALGORITHM = "HmacSHA256";

    /** Firma hex del cuerpo con el secreto dado (lo usa el simulador y, en prod, lo hace el proveedor). */
    public String sign(byte[] body, String secret) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(body));
        } catch (Exception ex) {
            throw new IllegalStateException("Cannot compute webhook signature", ex);
        }
    }

    /** True si la firma recibida coincide con la del cuerpo bajo el secreto del tenant. */
    public boolean isValid(byte[] body, String providedSignature, String secret) {
        if (secret == null || secret.isBlank() || providedSignature == null || providedSignature.isBlank()) {
            return false;
        }
        byte[] expected = sign(body, secret).getBytes(StandardCharsets.UTF_8);
        byte[] provided = providedSignature.trim().getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, provided);
    }
}
