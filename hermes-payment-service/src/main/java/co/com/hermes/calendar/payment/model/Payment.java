package co.com.hermes.calendar.payment.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

/** Pago de una cita. El importe y el dueño se copian de la cita (scheduling), no del cliente. */
@Entity
@Table(name = "payments")
public class Payment {

    @Id
    private UUID id;

    @Column(name = "appointment_id", nullable = false)
    private UUID appointmentId;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "customer_user_id", nullable = false)
    private UUID customerUserId;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status;

    @Column(nullable = false, length = 40)
    private String provider;

    @Column(name = "provider_reference", length = 120)
    private String providerReference;

    @Column(name = "checkout_url", length = 512)
    private String checkoutUrl;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    protected Payment() {
    }

    public static Payment initiate(UUID id, UUID appointmentId, UUID tenantId, UUID customerUserId,
                                   BigDecimal amount, String currency, String provider) {
        Payment payment = new Payment();
        payment.id = id;
        payment.appointmentId = appointmentId;
        payment.tenantId = tenantId;
        payment.customerUserId = customerUserId;
        payment.amount = amount;
        payment.currency = currency;
        payment.provider = provider;
        payment.status = PaymentStatus.PENDING;
        payment.createdAt = OffsetDateTime.now(ZoneOffset.UTC);
        payment.updatedAt = payment.createdAt;
        return payment;
    }

    /** Registra la sesión devuelta por la pasarela (referencia y URL de pago). */
    public void attachCheckout(String providerReference, String checkoutUrl) {
        this.providerReference = providerReference;
        this.checkoutUrl = checkoutUrl;
        this.updatedAt = OffsetDateTime.now(ZoneOffset.UTC);
    }

    public void markPaid() {
        this.status = PaymentStatus.PAID;
        this.updatedAt = OffsetDateTime.now(ZoneOffset.UTC);
    }

    public void markFailed() {
        this.status = PaymentStatus.FAILED;
        this.updatedAt = OffsetDateTime.now(ZoneOffset.UTC);
    }

    public boolean isPending() {
        return status == PaymentStatus.PENDING;
    }

    public UUID getId() {
        return id;
    }

    public UUID getAppointmentId() {
        return appointmentId;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public UUID getCustomerUserId() {
        return customerUserId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public String getProvider() {
        return provider;
    }

    public String getProviderReference() {
        return providerReference;
    }

    public String getCheckoutUrl() {
        return checkoutUrl;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
