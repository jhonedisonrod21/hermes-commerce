package co.com.hermes.calendar.notification.ingest;

import co.com.hermes.calendar.notification.client.IdentityClient;
import co.com.hermes.calendar.notification.client.UserContact;
import co.com.hermes.calendar.notification.model.Notification;
import co.com.hermes.calendar.notification.model.NotificationChannel;
import co.com.hermes.calendar.notification.model.NotificationDraft;
import co.com.hermes.calendar.notification.model.NotificationStatus;
import co.com.hermes.calendar.notification.render.EmailRenderer;
import co.com.hermes.calendar.notification.repository.NotificationRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificationIngestServiceTest {

    private final IdentityClient identity = mock(IdentityClient.class);
    private final EmailRenderer email = mock(EmailRenderer.class);
    private final NotificationRepository notifications = mock(NotificationRepository.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-06-29T12:00:00Z"), ZoneOffset.UTC);
    private final NotificationIngestService service = new NotificationIngestService(identity, email, notifications, clock);

    private final UUID userId = UUID.randomUUID();
    private final UUID appointmentId = UUID.randomUUID();

    @Test
    void confirmedWithContactQueuesEmailAndTwoSmsReminders() {
        when(identity.findContact(userId)).thenReturn(Optional.of(new UserContact(userId, "ana@acme.test", "+573001112233")));
        when(email.render(anyString(), anyMap())).thenReturn("<html>ok</html>");
        // Cita lejana: ambos recordatorios (24h y 1h) caen en el futuro.
        LocalDateTime slot = LocalDateTime.now(clock).plusDays(3);

        service.handleAppointmentEvent(new AppointmentEventRequest(
                AppointmentEventRequest.AppointmentEventType.CONFIRMED, appointmentId, userId, "Consulta", slot));

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notifications, org.mockito.Mockito.times(3)).save(captor.capture());
        List<Notification> saved = captor.getAllValues();
        assertThat(saved).filteredOn(n -> n.getChannel() == NotificationChannel.EMAIL).hasSize(1);
        assertThat(saved).filteredOn(n -> n.getChannel() == NotificationChannel.SMS).hasSize(2);
    }

    @Test
    void confirmedWithoutPhoneQueuesOnlyEmail() {
        when(identity.findContact(userId)).thenReturn(Optional.of(new UserContact(userId, "ana@acme.test", null)));
        when(email.render(anyString(), anyMap())).thenReturn("<html>ok</html>");
        LocalDateTime slot = LocalDateTime.now(clock).plusDays(3);

        service.handleAppointmentEvent(new AppointmentEventRequest(
                AppointmentEventRequest.AppointmentEventType.CONFIRMED, appointmentId, userId, "Consulta", slot));

        verify(notifications, org.mockito.Mockito.times(1)).save(any(Notification.class));
    }

    @Test
    void cancelledCancelsPendingReminders() {
        when(identity.findContact(userId)).thenReturn(Optional.of(new UserContact(userId, "ana@acme.test", "+573001112233")));
        when(email.render(anyString(), anyMap())).thenReturn("<html>ok</html>");
        Notification reminder = Notification.create(new NotificationDraft(NotificationChannel.SMS, "+573001112233",
                "APPOINTMENT_REMINDER", null, "rec", OffsetDateTime.now(clock).plusDays(1), appointmentId,
                appointmentId + ":REMINDER:24h"), 3);
        when(notifications.findByAppointmentIdAndStatus(appointmentId, NotificationStatus.PENDING))
                .thenReturn(List.of(reminder));

        service.handleAppointmentEvent(new AppointmentEventRequest(
                AppointmentEventRequest.AppointmentEventType.CANCELLED, appointmentId, userId, "Consulta",
                LocalDateTime.now(clock).plusDays(2)));

        assertThat(reminder.getStatus()).isEqualTo(NotificationStatus.CANCELLED);
    }
}
