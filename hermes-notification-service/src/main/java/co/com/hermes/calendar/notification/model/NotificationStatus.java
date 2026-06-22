package co.com.hermes.calendar.notification.model;

/** Estado de una notificación en la cola. */
public enum NotificationStatus {
    PENDING,
    SENT,
    FAILED,
    CANCELLED
}
