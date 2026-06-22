package co.com.hermes.calendar.notification.client;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Optional;
import java.util.UUID;

/** Acceso al contacto de un usuario por el endpoint interno de identity (clave compartida). */
@Component
public class IdentityClient {

    private static final String INTERNAL_KEY_HEADER = "X-Hermes-Internal-Key";

    private final RestClient identity;
    private final String internalApiKey;

    public IdentityClient(
            @Qualifier("hermesLoadBalancedRestClientBuilder") RestClient.Builder loadBalancedRestClientBuilder,
            @Value("${hermes.identity.base-url:http://hermes-identity-service}") String identityBaseUrl,
            @Value("${hermes.internal.api-key}") String internalApiKey
    ) {
        this.identity = loadBalancedRestClientBuilder.baseUrl(identityBaseUrl).build();
        this.internalApiKey = internalApiKey;
    }

    public Optional<UserContact> findContact(UUID userId) {
        UserContact contact = identity.get()
                .uri("/internal/users/{id}/contact", userId)
                .header(INTERNAL_KEY_HEADER, internalApiKey)
                .retrieve()
                .onStatus(status -> status.value() == HttpStatus.NOT_FOUND.value(), (request, response) -> { })
                .body(UserContact.class);
        return Optional.ofNullable(contact);
    }
}
