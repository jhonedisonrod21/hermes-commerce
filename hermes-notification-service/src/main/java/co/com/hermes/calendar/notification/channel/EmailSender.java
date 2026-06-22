package co.com.hermes.calendar.notification.channel;

import co.com.hermes.calendar.notification.model.NotificationChannel;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/** Envía emails HTML por SMTP. En local apunta a Mailpit (localhost:1025). */
@Component
public class EmailSender implements ChannelSender {

    private final JavaMailSender mailSender;
    private final String from;

    public EmailSender(JavaMailSender mailSender,
                       @Value("${hermes.notification.email.from:no-reply@hermes.local}") String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    @Override
    public NotificationChannel channel() {
        return NotificationChannel.EMAIL;
    }

    /** Logo de marca embebido (CID): las plantillas lo referencian como {@code cid:hermesLogo}. */
    private static final Resource BRAND_LOGO = new ClassPathResource("email/hermes-logo.png");

    @Override
    public void send(String recipient, String subject, String body) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            // multipart=true para poder incrustar el logo como recurso inline (related).
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(from);
            helper.setTo(recipient);
            helper.setSubject(subject == null ? "" : subject);
            helper.setText(body, true);
            if (BRAND_LOGO.exists()) {
                helper.addInline("hermesLogo", BRAND_LOGO, "image/png");
            }
            mailSender.send(message);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to send email to " + recipient, ex);
        }
    }
}
