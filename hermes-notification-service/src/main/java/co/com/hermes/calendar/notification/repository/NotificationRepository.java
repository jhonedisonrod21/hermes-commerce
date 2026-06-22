package co.com.hermes.calendar.notification.repository;

import co.com.hermes.calendar.notification.model.Notification;
import co.com.hermes.calendar.notification.model.NotificationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    /**
     * Toma un lote de notificaciones vencidas bloqueando sus filas y saltando las ya bloqueadas por
     * otra instancia ({@code FOR UPDATE SKIP LOCKED}). Así varios nodos pueden despachar en paralelo
     * sin enviar el mismo aviso dos veces. Debe invocarse dentro de una transacción.
     */
    @Query(value = "SELECT * FROM notifications WHERE status = 'PENDING' AND send_at <= :now "
            + "ORDER BY send_at LIMIT :limit FOR UPDATE SKIP LOCKED", nativeQuery = true)
    List<Notification> claimDue(@Param("now") OffsetDateTime now, @Param("limit") int limit);

    boolean existsByDedupeKey(String dedupeKey);

    /** Notificaciones de una cita en cierto estado (para cancelar recordatorios pendientes). */
    List<Notification> findByAppointmentIdAndStatus(UUID appointmentId, NotificationStatus status);
}
