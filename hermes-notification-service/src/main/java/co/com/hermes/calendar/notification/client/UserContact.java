package co.com.hermes.calendar.notification.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

/** Contacto de un usuario devuelto por identity. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record UserContact(UUID userId, String email, String phone) {

    public boolean hasEmail() {
        return email != null && !email.isBlank();
    }

    public boolean hasPhone() {
        return phone != null && !phone.isBlank();
    }
}
