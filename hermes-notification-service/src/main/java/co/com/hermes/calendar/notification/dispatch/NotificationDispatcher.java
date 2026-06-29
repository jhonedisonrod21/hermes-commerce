package co.com.hermes.calendar.notification.dispatch;

import co.com.hermes.calendar.notification.channel.ChannelSender;
import co.com.hermes.calendar.notification.model.Notification;
import co.com.hermes.calendar.notification.model.NotificationChannel;
import co.com.hermes.calendar.notification.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Despacha las notificaciones vencidas. Toma un lote con bloqueo {@code SKIP LOCKED} (seguro entre
 * varias instancias), envía cada una por su canal y, ante un fallo, reprograma con backoff hasta
 * agotar los reintentos. Lo dispara periódicamente {@link NotificationDispatchJob} (Quartz).
 */
@Component
public class NotificationDispatcher {

    private static final Logger log = LoggerFactory.getLogger(NotificationDispatcher.class);

    private final NotificationRepository notifications;
    private final Map<NotificationChannel, ChannelSender> senders = new EnumMap<>(NotificationChannel.class);
    private final int batchSize;

    public NotificationDispatcher(NotificationRepository notifications, List<ChannelSender> channelSenders,
                                  @Value("${hermes.notification.dispatch.batch-size:50}") int batchSize) {
        this.notifications = notifications;
        channelSenders.forEach(sender -> this.senders.put(sender.channel(), sender));
        this.batchSize = batchSize;
    }

    @Transactional
    public void dispatchDue() {
        List<Notification> due = notifications.claimDue(OffsetDateTime.now(ZoneOffset.UTC), batchSize);
        for (Notification notification : due) {
            send(notification);
        }
    }

    private void send(Notification notification) {
        ChannelSender sender = senders.get(notification.getChannel());
        if (sender == null) {
            notification.recordFailure("No sender for channel " + notification.getChannel(), OffsetDateTime.now(ZoneOffset.UTC));
            log.error("No sender configured for channel {} (notification {})",
                    notification.getChannel(), notification.getId());
            return;
        }
        try {
            sender.send(notification.getRecipient(), notification.getSubject(), notification.getBody());
            notification.markSent();
        } catch (RuntimeException ex) {
            OffsetDateTime nextAttempt = OffsetDateTime.now(ZoneOffset.UTC).plusSeconds(backoffSeconds(notification.getAttempts() + 1));
            boolean willRetry = notification.recordFailure(ex.getMessage(), nextAttempt);
            log.warn("Notification {} send failed (attempt {}){}: {}", notification.getId(),
                    notification.getAttempts(), willRetry ? ", will retry" : ", giving up", ex.getMessage());
        }
    }

    /** Backoff: 60s, 120s, 240s… acotado a 600s. */
    private long backoffSeconds(int attempt) {
        return Math.min((long) (30L * Math.pow(2, attempt)), 600L);
    }
}
