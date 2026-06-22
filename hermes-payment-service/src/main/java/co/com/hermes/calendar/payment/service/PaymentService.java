package co.com.hermes.calendar.payment.service;

import co.com.hermes.calendar.payment.client.AppointmentView;
import co.com.hermes.calendar.payment.client.SchedulingClient;
import co.com.hermes.calendar.payment.gateway.CheckoutCommand;
import co.com.hermes.calendar.payment.gateway.CheckoutSession;
import co.com.hermes.calendar.payment.gateway.PaymentGatewayPort;
import co.com.hermes.calendar.payment.model.Payment;
import co.com.hermes.calendar.payment.model.PaymentStatus;
import co.com.hermes.calendar.payment.repository.PaymentRepository;
import co.com.hermes.calendar.payment.web.CheckoutResponse;
import co.com.hermes.calendar.payment.web.PaymentResponse;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Abre el cobro de una cita pendiente de pago. El importe y el dueño se toman de la cita (vía endpoint
 * interno de scheduling), nunca del cliente. Es idempotente: si la cita ya tiene un pago vivo lo
 * devuelve en lugar de duplicar el cobro.
 */
@Service
public class PaymentService {

    private static final List<PaymentStatus> LIVE = List.of(PaymentStatus.PENDING, PaymentStatus.PAID);

    private final SchedulingClient scheduling;
    private final PaymentGatewayPort gateway;
    private final PaymentRepository payments;

    public PaymentService(SchedulingClient scheduling, PaymentGatewayPort gateway, PaymentRepository payments) {
        this.scheduling = scheduling;
        this.gateway = gateway;
        this.payments = payments;
    }

    @Transactional
    public CheckoutResponse startCheckout(UUID callerUserId, UUID appointmentId) {
        AppointmentView appointment = scheduling.findAppointment(appointmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Appointment not found"));

        if (!appointment.customerUserId().equals(callerUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your appointment");
        }
        if (!appointment.requiresOnlinePayment() || !appointment.isPendingPayment()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Appointment is not awaiting payment");
        }
        BigDecimal amount = appointment.priceAmount();
        if (amount == null || amount.signum() <= 0 || appointment.priceCurrency() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Appointment has no payable price");
        }

        // Idempotencia: un cobro ya vivo (pendiente o pagado) para esta cita se reutiliza.
        List<Payment> live = payments.findByAppointmentIdAndStatusIn(appointmentId, LIVE);
        if (!live.isEmpty()) {
            return CheckoutResponse.from(live.get(0));
        }

        Payment payment = Payment.initiate(UUID.randomUUID(), appointmentId, appointment.tenantId(),
                callerUserId, amount, appointment.priceCurrency(), gateway.provider());
        CheckoutSession session = gateway.createCheckout(
                new CheckoutCommand(payment.getId(), appointmentId, amount, appointment.priceCurrency()));
        payment.attachCheckout(session.providerReference(), session.checkoutUrl());

        try {
            return CheckoutResponse.from(payments.saveAndFlush(payment));
        } catch (DataIntegrityViolationException ex) {
            // Carrera: otro checkout creó el pago vivo primero (índice único por cita). Devolvemos el suyo.
            return payments.findByAppointmentIdAndStatusIn(appointmentId, LIVE).stream()
                    .findFirst()
                    .map(CheckoutResponse::from)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Payment already in progress"));
        }
    }

    @Transactional(readOnly = true)
    public PaymentResponse getForCustomer(UUID paymentId, UUID callerUserId) {
        return PaymentResponse.from(payments.findByIdAndCustomerUserId(paymentId, callerUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found")));
    }
}
