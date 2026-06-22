package co.com.hermes.calendar.payment.webhook;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Firma y verifica los webhooks de pago con HMAC-SHA256 sobre el cuerpo crudo, usando un secreto
 * compartido con el proveedor. La verificación es en tiempo constante (sin fuga por temporización).
 */
@Component
public class WebhookSignatureVerifier {

    private static final String ALGORITHM = "HmacSHA256";

    private final byte[] secret;

    public WebhookSignatureVerifier(@Value("${hermes.payment.webhook-secret}") String secret) {
        this.secret = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
    }

    /** Calcula la firma hex del cuerpo (usado por el proveedor real y por el simulador local). */
    public String sign(byte[] body) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret, ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(body));
        } catch (Exception ex) {
            throw new IllegalStateException("Cannot compute webhook signature", ex);
        }
    }

    /** True si la firma recibida coincide con la del cuerpo (comparación en tiempo constante). */
    public boolean isValid(byte[] body, String providedSignature) {
        if (secret.length == 0 || providedSignature == null || providedSignature.isBlank()) {
            return false;
        }
        byte[] expected = sign(body).getBytes(StandardCharsets.UTF_8);
        byte[] provided = providedSignature.trim().getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, provided);
    }
}
