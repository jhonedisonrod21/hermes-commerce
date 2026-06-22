package co.com.hermes.calendar.notification.channel;

import co.com.hermes.calendar.notification.model.NotificationChannel;

/** Adaptador de salida de un canal concreto (email, SMS). */
public interface ChannelSender {

    NotificationChannel channel();

    /** Envía el contenido ya renderizado. Lanza excepción si falla (el dispatcher reintenta). */
    void send(String recipient, String subject, String body);
}
