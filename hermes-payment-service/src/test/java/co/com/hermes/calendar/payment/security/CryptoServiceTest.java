package co.com.hermes.calendar.payment.security;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class CryptoServiceTest {

    // base64 de 32 bytes (AES-256).
    private final CryptoService crypto = new CryptoService(
            Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes()));

    @Test
    void roundTripsValue() {
        String secret = "sk_live_super_secret_value";
        String enc = crypto.encrypt(secret);

        assertThat(enc).isNotEqualTo(secret);          // realmente cifrado
        assertThat(crypto.decrypt(enc)).isEqualTo(secret);
    }

    @Test
    void producesDifferentCiphertextEachTime() {
        // IV aleatorio: dos cifrados del mismo valor difieren, pero ambos descifran igual.
        String a = crypto.encrypt("same");
        String b = crypto.encrypt("same");

        assertThat(a).isNotEqualTo(b);
        assertThat(crypto.decrypt(a)).isEqualTo("same");
        assertThat(crypto.decrypt(b)).isEqualTo("same");
    }

    @Test
    void handlesNull() {
        assertThat(crypto.encrypt(null)).isNull();
        assertThat(crypto.decrypt(null)).isNull();
    }
}
