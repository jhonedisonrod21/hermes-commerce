package co.com.hermes.calendar.payment.gateway;

/** Datos del pagador exigidos por PSE (persona, documento y contacto). */
public record PayerInfo(
        String legalType,       // NATURAL | JURIDICAL
        String documentType,    // CC, NIT, CE, ...
        String documentNumber,
        String fullName,
        String email,
        String phone
) {
}
