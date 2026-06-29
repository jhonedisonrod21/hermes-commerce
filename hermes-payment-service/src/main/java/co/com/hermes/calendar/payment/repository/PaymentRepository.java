package co.com.hermes.calendar.payment.repository;

import co.com.hermes.calendar.payment.model.Payment;
import co.com.hermes.calendar.payment.model.PaymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    /** Pagos de una cita en ciertos estados (para detectar un cobro ya vivo y ser idempotentes). */
    List<Payment> findByAppointmentIdAndStatusIn(UUID appointmentId, Collection<PaymentStatus> statuses);

    Optional<Payment> findByProviderReference(String providerReference);

    Optional<Payment> findByIdAndCustomerUserId(UUID id, UUID customerUserId);

    /** Mis pagos (cliente). */
    Page<Payment> findByCustomerUserId(UUID customerUserId, Pageable pageable);

    /** Pagos recibidos por un tenant. */
    Page<Payment> findByTenantId(UUID tenantId, Pageable pageable);

    /** Último pago de una cita en un estado dado dentro de un tenant (p. ej. el cobro PAGADO). */
    Optional<Payment> findFirstByAppointmentIdAndTenantIdAndStatusOrderByCreatedAtDesc(
            UUID appointmentId, UUID tenantId, PaymentStatus status);

    /** Pagos de un tenant en un estado dado dentro de un rango [from, to) (informe de ventas). */
    List<Payment> findByTenantIdAndStatusAndCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtAsc(
            UUID tenantId, PaymentStatus status, OffsetDateTime from, OffsetDateTime to);
}
