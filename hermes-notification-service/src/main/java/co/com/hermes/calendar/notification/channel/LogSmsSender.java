package co.com.hermes.calendar.notification.channel;

import co.com.hermes.calendar.notification.model.NotificationChannel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * SMS falso para el MVP: registra el mensaje en el log en lugar de enviarlo. Se sustituye por un
 * proveedor real (p. ej. Twilio) implementando {@link ChannelSender} para el canal SMS.
 */
@Component
public class LogSmsSender implements ChannelSender {

    private static final Logger log = LoggerFactory.getLogger(LogSmsSender.class);

    @Override
    public NotificationChannel channel() {
        return NotificationChannel.SMS;
    }

    @Override
    public void send(String recipient, String subject, String body) {
        log.info("[FAKE-SMS] -> {} : {}", recipient, body);
    }
}
