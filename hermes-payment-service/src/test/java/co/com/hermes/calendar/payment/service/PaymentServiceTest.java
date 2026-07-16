package co.com.hermes.calendar.payment.service;

import co.com.hermes.calendar.payment.client.AppointmentView;
import co.com.hermes.calendar.payment.client.SchedulingClient;
import co.com.hermes.calendar.payment.gateway.CheckoutSession;
import co.com.hermes.calendar.payment.gateway.PayerInfo;
import co.com.hermes.calendar.payment.gateway.PaymentGatewayPort;
import co.com.hermes.calendar.payment.gateway.PaymentGateways;
import co.com.hermes.calendar.payment.merchant.GatewayCredentials;
import co.com.hermes.calendar.payment.merchant.PaymentProvider;
import co.com.hermes.calendar.payment.merchant.TenantPaymentConfigService;
import co.com.hermes.calendar.payment.model.Payment;
import co.com.hermes.calendar.payment.model.PaymentStatus;
import co.com.hermes.calendar.payment.repository.PaymentRepository;
import co.com.hermes.calendar.payment.web.CheckoutRequest;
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
    private final PaymentGateways gateways = mock(PaymentGateways.class);
    private final PaymentGatewayPort gateway = mock(PaymentGatewayPort.class);
    private final TenantPaymentConfigService tenantConfig = mock(TenantPaymentConfigService.class);
    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final PaymentService service =
            new PaymentService(scheduling, gateways, tenantConfig, payments, "http://return");

    private final UUID appointmentId = UUID.randomUUID();
    private final UUID tenantId = UUID.randomUUID();
    private final UUID caller = UUID.randomUUID();

    private AppointmentView payable(UUID owner) {
        return new AppointmentView(appointmentId, tenantId, UUID.randomUUID(), owner,
                "PENDING_PAYMENT", new BigDecimal("50000.00"), "COP", true);
    }

    private CheckoutRequest request() {
        return new CheckoutRequest(appointmentId, "1022",
                new PayerInfo("NATURAL", "CC", "123", "Ana", "ana@acme.test", "+57300"), true);
    }

    private void tenantConfigured() {
        when(tenantConfig.resolveCredentials(tenantId)).thenReturn(Optional.of(
                new GatewayCredentials(PaymentProvider.FAKE_PSE, "m", "pub", "priv", "secret", null)));
        when(gateways.forProvider(PaymentProvider.FAKE_PSE)).thenReturn(gateway);
    }

    @Test
    void opensPseCheckoutUsingTenantConfig() {
        when(scheduling.findAppointment(appointmentId)).thenReturn(Optional.of(payable(caller)));
        tenantConfigured();
        when(payments.findByAppointmentIdAndStatusIn(eq(appointmentId), anyCollection())).thenReturn(List.of());
        when(gateway.createCheckout(any(), any())).thenReturn(new CheckoutSession("tx_1", "http://bank/redirect"));
        when(payments.saveAndFlush(any(Payment.class))).thenAnswer(i -> i.getArgument(0));

        CheckoutResponse response = service.startCheckout(caller, request());

        assertThat(response.status()).isEqualTo(PaymentStatus.PENDING);
        assertThat(response.checkoutUrl()).isEqualTo("http://bank/redirect");
    }

    @Test
    void rejectsWhenTenantHasNoPaymentConfig() {
        when(scheduling.findAppointment(appointmentId)).thenReturn(Optional.of(payable(caller)));
        when(tenantConfig.resolveCredentials(tenantId)).thenReturn(Optional.empty());

        var request = request();
        assertThatThrownBy(() -> service.startCheckout(caller, request))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.CONFLICT);
        verify(gateway, never()).createCheckout(any(), any());
    }

    @Test
    void rejectsForeignAppointment() {
        when(scheduling.findAppointment(appointmentId)).thenReturn(Optional.of(payable(UUID.randomUUID())));

        var request = request();
        assertThatThrownBy(() -> service.startCheckout(caller, request))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void reusesExistingLivePayment() {
        Payment existing = Payment.initiate(UUID.randomUUID(), appointmentId, tenantId, caller,
                new BigDecimal("50000.00"), "COP", "FAKE_PSE");
        existing.attachCheckout("tx_1", "http://bank/redirect");
        when(scheduling.findAppointment(appointmentId)).thenReturn(Optional.of(payable(caller)));
        tenantConfigured();
        when(payments.findByAppointmentIdAndStatusIn(eq(appointmentId), anyCollection())).thenReturn(List.of(existing));

        CheckoutResponse response = service.startCheckout(caller, request());

        assertThat(response.paymentId()).isEqualTo(existing.getId());
        verify(gateway, never()).createCheckout(any(), any());
    }
}
