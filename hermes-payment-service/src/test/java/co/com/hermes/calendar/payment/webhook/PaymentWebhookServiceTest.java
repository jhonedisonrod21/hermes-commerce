package co.com.hermes.calendar.payment.webhook;

import co.com.hermes.calendar.payment.model.OutboxMessage;
import co.com.hermes.calendar.payment.model.Payment;
import co.com.hermes.calendar.payment.model.PaymentStatus;
import co.com.hermes.calendar.payment.notification.NotificationClient;
import co.com.hermes.calendar.payment.repository.OutboxRepository;
import co.com.hermes.calendar.payment.repository.PaymentRepository;
import co.com.hermes.calendar.payment.repository.ProcessedWebhookEventRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentWebhookServiceTest {

    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final OutboxRepository outbox = mock(OutboxRepository.class);
    private final ProcessedWebhookEventRepository processed = mock(ProcessedWebhookEventRepository.class);
    private final NotificationClient notificationClient = mock(NotificationClient.class);
    private final PaymentWebhookService service = new PaymentWebhookService(payments, outbox, processed, notificationClient);

    private Payment pendingPayment() {
        return Payment.initiate(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                new BigDecimal("50000.00"), "COP", "FAKE");
    }

    @Test
    void paidEventMarksPaidAndQueuesOutbox() {
        Payment payment = pendingPayment();
        when(processed.existsById("evt_1")).thenReturn(false);
        when(payments.findByProviderReference("fake_ref")).thenReturn(Optional.of(payment));

        service.handle("fake", new WebhookEvent("evt_1", "fake_ref", "PAID"));

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PAID);
        verify(outbox).save(any(OutboxMessage.class));
        verify(processed).save(any());
    }

    @Test
    void duplicateEventIsIgnored() {
        when(processed.existsById("evt_1")).thenReturn(true);

        service.handle("fake", new WebhookEvent("evt_1", "fake_ref", "PAID"));

        verify(payments, never()).findByProviderReference(any());
        verify(outbox, never()).save(any());
    }

    @Test
    void alreadyPaidPaymentDoesNotQueueAgain() {
        Payment payment = pendingPayment();
        payment.markPaid();
        when(processed.existsById("evt_2")).thenReturn(false);
        when(payments.findByProviderReference("fake_ref")).thenReturn(Optional.of(payment));

        service.handle("fake", new WebhookEvent("evt_2", "fake_ref", "PAID"));

        verify(outbox, never()).save(any());
        verify(processed, times(1)).save(any());
    }

    @Test
    void failedEventMarksPaymentFailed() {
        Payment payment = pendingPayment();
        when(processed.existsById("evt_3")).thenReturn(false);
        when(payments.findByProviderReference("fake_ref")).thenReturn(Optional.of(payment));

        service.handle("fake", new WebhookEvent("evt_3", "fake_ref", "FAILED"));

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.FAILED);
        verify(outbox, never()).save(any());
    }
}
