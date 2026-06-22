package co.com.hermes.calendar.notification.render;

import org.junit.jupiter.api.Test;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Renderiza las plantillas reales con un motor Thymeleaf equivalente al de Spring, para verificar que
 * los fragmentos (header/footer + logo) resuelven y las variables se sustituyen sin levantar la app.
 */
class EmailTemplateRenderTest {

    private final EmailRenderer renderer = new EmailRenderer(buildEngine());

    private static TemplateEngine buildEngine() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");
        TemplateEngine engine = new TemplateEngine();
        engine.setTemplateResolver(resolver);
        return engine;
    }

    @Test
    void appointmentConfirmedIncludesBrandHeaderAndData() {
        String html = renderer.render("appointment-confirmed",
                Map.of("offeringName", "Consulta general", "whenText", "02/07/2026 a las 10:30"));

        assertThat(html).contains("cid:hermesLogo");          // logo embebido (fragmento header)
        assertThat(html).contains("Hermes");                  // wordmark de marca
        assertThat(html).contains("Consulta general");        // variable
        assertThat(html).contains("02/07/2026 a las 10:30");
        assertThat(html).contains("CONFIRMADA");
        assertThat(html).contains("#0D347A");                 // azul de marca del design system
    }

    @Test
    void passwordResetIncludesLinkAndExpiry() {
        String html = renderer.render("password-reset",
                Map.of("resetUrl", "http://front/reset-password?token=abc123",
                        "expiresMinutes", 30, "displayName", "ana"));

        assertThat(html).contains("http://front/reset-password?token=abc123");
        assertThat(html).contains("Restablece tu contraseña");
        assertThat(html).contains("30");
        assertThat(html).contains("cid:hermesLogo");
    }

    @Test
    void paymentConfirmedRendersAmount() {
        String html = renderer.render("payment-confirmed", Map.of("amountText", "50000 COP"));

        assertThat(html).contains("50000 COP");
        assertThat(html).contains("PAGO RECIBIDO");
    }
}
