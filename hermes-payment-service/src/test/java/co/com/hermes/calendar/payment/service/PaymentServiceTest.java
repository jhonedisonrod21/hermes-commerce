package co.com.hermes.calendar.payment.service;

import co.com.hermes.calendar.payment.client.AppointmentView;
import co.com.hermes.calendar.payment.client.SchedulingClient;
import co.com.hermes.calendar.payment.gateway.CheckoutSession;
import co.com.hermes.calendar.payment.gateway.PaymentGatewayPort;
import co.com.hermes.calendar.payment.model.Payment;
import co.com.hermes.calendar.payment.model.PaymentStatus;
import co.com.hermes.calendar.payment.repository.PaymentRepository;
import co.com.hermes.calendar.payment.web.CheckoutResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentServiceTest {

    private final SchedulingClient scheduling = mock(SchedulingClient.class);
    private final PaymentGatewayPort gateway = mock(PaymentGatewayPort.class);
    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final PaymentService service = new PaymentService(scheduling, gateway, payments);

    private final UUID appointmentId = UUID.randomUUID();
    private final UUID tenantId = UUID.randomUUID();
    private final UUID caller = UUID.randomUUID();

    private AppointmentView payable(UUID owner) {
        return new AppointmentView(appointmentId, tenantId, UUID.randomUUID(), owner,
                "PENDING_PAYMENT", new BigDecimal("50000.00"), "COP", true);
    }

    @Test
    void opensCheckoutForPayableAppointment() {
        when(scheduling.findAppointment(appointmentId)).thenReturn(Optional.of(payable(caller)));
        when(payments.findByAppointmentIdAndStatusIn(eq(appointmentId), anyCollection())).thenReturn(List.of());
        when(gateway.provider()).thenReturn("FAKE");
        when(gateway.createCheckout(any())).thenReturn(new CheckoutSession("fake_ref", "http://pay/fake_ref"));
        when(payments.saveAndFlush(any(Payment.class))).thenAnswer(i -> i.getArgument(0));

        CheckoutResponse response = service.startCheckout(caller, appointmentId);

        assertThat(response.status()).isEqualTo(PaymentStatus.PENDING);
        assertThat(response.checkoutUrl()).isEqualTo("http://pay/fake_ref");
    }

    @Test
    void reusesExistingLivePayment() {
        Payment existing = Payment.initiate(UUID.randomUUID(), appointmentId, tenantId, caller,
                new BigDecimal("50000.00"), "COP", "FAKE");
        existing.attachCheckout("fake_ref", "http://pay/fake_ref");
        when(scheduling.findAppointment(appointmentId)).thenReturn(Optional.of(payable(caller)));
        when(payments.findByAppointmentIdAndStatusIn(eq(appointmentId), anyCollection())).thenReturn(List.of(existing));

        CheckoutResponse response = service.startCheckout(caller, appointmentId);

        assertThat(response.paymentId()).isEqualTo(existing.getId());
        verify(gateway, never()).createCheckout(any());
        verify(payments, never()).saveAndFlush(any());
    }

    @Test
    void rejectsForeignAppointment() {
        when(scheduling.findAppointment(appointmentId)).thenReturn(Optional.of(payable(UUID.randomUUID())));

        assertThatThrownBy(() -> service.startCheckout(caller, appointmentId))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void rejectsAppointmentNotAwaitingPayment() {
        AppointmentView confirmed = new AppointmentView(appointmentId, tenantId, UUID.randomUUID(), caller,
                "CONFIRMED", new BigDecimal("50000.00"), "COP", true);
        when(scheduling.findAppointment(appointmentId)).thenReturn(Optional.of(confirmed));

        assertThatThrownBy(() -> service.startCheckout(caller, appointmentId))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.CONFLICT);
    }
}
