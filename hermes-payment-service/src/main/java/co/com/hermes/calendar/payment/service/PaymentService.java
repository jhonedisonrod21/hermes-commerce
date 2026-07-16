package co.com.hermes.calendar.payment.service;

import co.com.hermes.calendar.payment.client.AppointmentView;
import co.com.hermes.calendar.payment.client.SchedulingClient;
import co.com.hermes.calendar.payment.gateway.CheckoutSession;
import co.com.hermes.calendar.payment.gateway.FinancialInstitution;
import co.com.hermes.calendar.payment.gateway.PaymentGatewayPort;
import co.com.hermes.calendar.payment.gateway.PaymentGateways;
import co.com.hermes.calendar.payment.gateway.PseCheckoutCommand;
import co.com.hermes.calendar.payment.merchant.GatewayCredentials;
import co.com.hermes.calendar.payment.merchant.PaymentProvider;
import co.com.hermes.calendar.payment.merchant.TenantPaymentConfigService;
import co.com.hermes.calendar.payment.model.Payment;
import co.com.hermes.calendar.payment.model.PaymentStatus;
import co.com.hermes.calendar.payment.repository.PaymentRepository;
import co.com.hermes.calendar.payment.web.CheckoutRequest;
import co.com.hermes.calendar.payment.web.CheckoutResponse;
import co.com.hermes.calendar.payment.web.PaymentAcceptanceResponse;
import co.com.hermes.calendar.payment.web.PaymentResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Abre el cobro PSE de una cita pendiente. El importe y el dueño se toman de la cita (vía scheduling),
 * nunca del cliente, y el cobro usa la <b>configuración del tenant dueño del servicio</b> (cuenta
 * propia). Es idempotente: si la cita ya tiene un pago vivo, lo devuelve.
 */
@Service
public class PaymentService {

    private static final List<PaymentStatus> LIVE = List.of(PaymentStatus.PENDING, PaymentStatus.PAID);

    private final SchedulingClient scheduling;
    private final PaymentGateways gateways;
    private final TenantPaymentConfigService tenantConfig;
    private final PaymentRepository payments;
    private final String returnUrl;

    public PaymentService(SchedulingClient scheduling, PaymentGateways gateways,
                          TenantPaymentConfigService tenantConfig, PaymentRepository payments,
                          @Value("${hermes.payment.wompi.return-url:http://127.0.0.1:5173/payment/return}") String returnUrl) {
        this.scheduling = scheduling;
        this.gateways = gateways;
        this.tenantConfig = tenantConfig;
        this.payments = payments;
        this.returnUrl = returnUrl;
    }

    /** Bancos PSE disponibles para pagar una cita (según el proveedor configurado por su tenant). */
    @Transactional(readOnly = true)
    public List<FinancialInstitution> listBanks(UUID callerUserId, UUID appointmentId) {
        AppointmentView appointment = requirePayable(callerUserId, appointmentId);
        GatewayCredentials creds = requireCredentials(appointment.tenantId());
        return gateways.forProvider(creds.provider()).listBanks(creds);
    }

    /** Contratos (T&C + datos personales) que el usuario debe aceptar antes de pagar esta cita. */
    @Transactional(readOnly = true)
    public PaymentAcceptanceResponse acceptanceInfo(UUID callerUserId, UUID appointmentId) {
        AppointmentView appointment = requirePayable(callerUserId, appointmentId);
        GatewayCredentials creds = requireCredentials(appointment.tenantId());
        return PaymentAcceptanceResponse.from(gateways.forProvider(creds.provider()).acceptance(creds));
    }

    @Transactional
    public CheckoutResponse startCheckout(UUID callerUserId, CheckoutRequest request) {
        AppointmentView appointment = requirePayable(callerUserId, request.appointmentId());
        BigDecimal amount = appointment.priceAmount();
        if (amount == null || amount.signum() <= 0 || appointment.priceCurrency() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Appointment has no payable price");
        }
        GatewayCredentials creds = requireCredentials(appointment.tenantId());

        // Aceptación de contratos: Wompi la exige (T&C + tratamiento de datos). El usuario los aceptó en
        // el front; si no llega la confirmación, no se abre el cobro.
        if (creds.provider() == PaymentProvider.WOMPI && !Boolean.TRUE.equals(request.acceptTerms())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Debe aceptar los términos y la autorización de tratamiento de datos para pagar");
        }

        // Idempotencia: un cobro ya vivo (pendiente o pagado) para esta cita se reutiliza.
        List<Payment> live = payments.findByAppointmentIdAndStatusIn(request.appointmentId(), LIVE);
        if (!live.isEmpty()) {
            return CheckoutResponse.from(live.get(0));
        }

        PaymentGatewayPort gateway = gateways.forProvider(creds.provider());
        Payment payment = Payment.initiate(UUID.randomUUID(), request.appointmentId(), appointment.tenantId(),
                callerUserId, amount, appointment.priceCurrency(), creds.provider().name());
        CheckoutSession session = gateway.createCheckout(new PseCheckoutCommand(
                payment.getId(), request.appointmentId(), amount, appointment.priceCurrency(),
                request.financialInstitutionCode(), request.payer(), returnUrl), creds);
        payment.attachCheckout(session.providerReference(), session.checkoutUrl());

        try {
            return CheckoutResponse.from(payments.saveAndFlush(payment));
        } catch (DataIntegrityViolationException _) {
            // Carrera: otro checkout creó el pago vivo primero (índice único por cita). Devolvemos el suyo.
            return payments.findByAppointmentIdAndStatusIn(request.appointmentId(), LIVE).stream()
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

    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<PaymentResponse> listForCustomer(
            UUID callerUserId, org.springframework.data.domain.Pageable pageable) {
        return payments.findByCustomerUserId(callerUserId, pageable).map(PaymentResponse::from);
    }

    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<PaymentResponse> listForTenant(
            UUID tenantId, org.springframework.data.domain.Pageable pageable) {
        return payments.findByTenantId(tenantId, pageable).map(PaymentResponse::from);
    }

    /** Cobro PAGADO de una cita dentro del establecimiento (para mostrar el comprobante). 404 si no lo hay. */
    @Transactional(readOnly = true)
    public PaymentResponse paidForTenant(UUID tenantId, UUID appointmentId) {
        return PaymentResponse.from(
                payments.findFirstByAppointmentIdAndTenantIdAndStatusOrderByCreatedAtDesc(
                        appointmentId, tenantId, PaymentStatus.PAID)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No paid payment for appointment")));
    }

    private AppointmentView requirePayable(UUID callerUserId, UUID appointmentId) {
        AppointmentView appointment = scheduling.findAppointment(appointmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Appointment not found"));
        if (!appointment.customerUserId().equals(callerUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your appointment");
        }
        if (!appointment.requiresOnlinePayment() || !appointment.isPendingPayment()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Appointment is not awaiting payment");
        }
        return appointment;
    }

    private GatewayCredentials requireCredentials(UUID tenantId) {
        return tenantConfig.resolveCredentials(tenantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                        "The establishment has not configured online payments"));
    }
}
