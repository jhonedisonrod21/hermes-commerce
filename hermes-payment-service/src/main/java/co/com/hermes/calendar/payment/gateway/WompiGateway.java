package co.com.hermes.calendar.payment.gateway;

import co.com.hermes.calendar.payment.merchant.GatewayCredentials;
import co.com.hermes.calendar.payment.merchant.PaymentProvider;
import co.com.hermes.calendar.payment.webhook.WebhookEvent;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Adaptador REAL de Wompi (Colombia) para {@code dev}/{@code prod}. Habla contra la API de Wompi
 * ({@code hermes.payment.wompi.base-url} = {@code https://sandbox.wompi.co/v1} en dev,
 * {@code https://production.wompi.co/v1} en prod) usando las <b>credenciales del tenant</b> que su
 * administrador configuró (modelo "cuenta propia"): llave pública, llave privada, secreto de eventos y
 * secreto de integridad. Ninguna llave es global; cada cobro se ensambla con las del tenant dueño.
 *
 * <p>Checkout PSE por API: (1) token de aceptación de T&amp;C ({@code GET /merchants/{pub}}), (2) firma de
 * integridad {@code SHA256(reference+amount_in_cents+currency+integrity_secret)}, (3)
 * {@code POST /transactions} con Bearer de la llave privada. El webhook {@code transaction.updated} se
 * verifica con el esquema de Wompi (SHA256 de las {@code signature.properties}+{@code timestamp}+secreto
 * de eventos).
 *
 * <p><b>Nota:</b> Wompi envía los webhooks a una URL pública HTTPS del dashboard; no alcanza un entorno
 * local por DNS. Para pruebas locales usar un túnel público o el <i>polling</i> de la transacción.
 */
@Component
@Profile({"dev", "prod"})
public class WompiGateway implements PaymentGatewayPort {

    private final RestClient wompi;
    private final ObjectMapper objectMapper;

    public WompiGateway(RestClient.Builder restClientBuilder,
                        @Value("${hermes.payment.wompi.base-url}") String baseUrl,
                        ObjectMapper objectMapper) {
        this.wompi = restClientBuilder.baseUrl(baseUrl).build();
        this.objectMapper = objectMapper;
    }

    @Override
    public PaymentProvider provider() {
        return PaymentProvider.WOMPI;
    }

    @Override
    public List<FinancialInstitution> listBanks(GatewayCredentials credentials) {
        BanksEnvelope resp = wompi.get()
                .uri("/pse/financial_institutions")
                .header("Authorization", "Bearer " + credentials.publicKey())
                .retrieve()
                .body(BanksEnvelope.class);
        if (resp == null || resp.data() == null) {
            return List.of();
        }
        return resp.data().stream().map(b -> new FinancialInstitution(b.code(), b.name())).toList();
    }

    @Override
    public AcceptanceInfo acceptance(GatewayCredentials credentials) {
        MerchantData merchant = fetchMerchant(credentials.publicKey());
        PresignedAcceptance terms = merchant.presignedAcceptance();
        PresignedAcceptance personalData = merchant.presignedPersonalDataAuth();
        return new AcceptanceInfo(
                terms != null ? terms.acceptanceToken() : null,
                terms != null ? terms.permalink() : null,
                personalData != null ? personalData.acceptanceToken() : null,
                personalData != null ? personalData.permalink() : null);
    }

    @Override
    public CheckoutSession createCheckout(PseCheckoutCommand command, GatewayCredentials credentials) {
        long amountInCents = command.amount().movePointRight(2).longValueExact();
        String reference = command.paymentId().toString();
        String currency = command.currency();

        // Tokens de aceptación (T&C + tratamiento de datos): obligatorios para procesar el pago.
        // El usuario ya los aceptó en el front (checkboxes); aquí se adjuntan a la transacción.
        AcceptanceInfo acc = acceptance(credentials);
        if (acc.acceptanceToken() == null) {
            throw new IllegalStateException("Wompi no devolvió el token de aceptación (T&C)");
        }
        String integrity = sha256Hex(reference + amountInCents + currency + nullToEmpty(credentials.integritySecret()));

        PayerInfo payer = command.payer();
        Map<String, Object> paymentMethod = new LinkedHashMap<>();
        paymentMethod.put("type", "PSE");
        // Wompi: 0 = persona natural, 1 = jurídica.
        paymentMethod.put("user_type", "JURIDICAL".equalsIgnoreCase(payer.legalType()) ? 1 : 0);
        paymentMethod.put("user_legal_id_type", payer.documentType());
        paymentMethod.put("user_legal_id", payer.documentNumber());
        paymentMethod.put("financial_institution_code", command.financialInstitutionCode());
        paymentMethod.put("payment_description", "Hermes - pago de cita " + command.appointmentId());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("acceptance_token", acc.acceptanceToken());
        // Autorización de datos personales: se envía si el comercio la tiene configurada.
        if (acc.personalDataAuthToken() != null) {
            body.put("accept_personal_auth", acc.personalDataAuthToken());
        }
        body.put("amount_in_cents", amountInCents);
        body.put("currency", currency);
        body.put("customer_email", payer.email());
        body.put("reference", reference);
        body.put("signature", integrity);
        body.put("redirect_url", command.returnUrl());
        body.put("payment_method", paymentMethod);

        TxEnvelope resp = wompi.post()
                .uri("/transactions")
                .header("Authorization", "Bearer " + credentials.privateKey())
                .body(body)
                .retrieve()
                .body(TxEnvelope.class);
        if (resp == null || resp.data() == null || resp.data().id() == null) {
            throw new IllegalStateException("Wompi no devolvió la transacción");
        }
        String asyncUrl = resp.data().paymentMethod() != null && resp.data().paymentMethod().extra() != null
                ? resp.data().paymentMethod().extra().asyncPaymentUrl()
                : null;
        // providerReference = id de la transacción Wompi; el webhook llegará con ese mismo id.
        return new CheckoutSession(resp.data().id(), asyncUrl);
    }

    @Override
    public WebhookEvent parseWebhook(byte[] rawBody) {
        try {
            JsonNode tx = objectMapper.readTree(rawBody).path("data").path("transaction");
            String txId = tx.path("id").asText(null);
            String status = tx.path("status").asText("");
            WebhookEvent.Outcome outcome = switch (status.toUpperCase(Locale.ROOT)) {
                case "APPROVED" -> WebhookEvent.Outcome.PAID;
                case "DECLINED", "VOIDED", "ERROR" -> WebhookEvent.Outcome.FAILED;
                default -> WebhookEvent.Outcome.PENDING; // PENDING u otros: no cambia el estado del pago
            };
            // Wompi no trae un id de evento propio: idempotencia por (transacción + estado);
            // un reintento del mismo evento repite ambos y se descarta.
            return new WebhookEvent(txId + ":" + status, txId, outcome);
        } catch (Exception ex) {
            throw new IllegalArgumentException("Malformed Wompi webhook payload", ex);
        }
    }

    @Override
    public boolean verifyWebhook(byte[] rawBody, Map<String, String> headers, String eventsSecret) {
        if (eventsSecret == null || eventsSecret.isBlank()) {
            return false;
        }
        try {
            JsonNode root = objectMapper.readTree(rawBody);
            JsonNode data = root.path("data");
            JsonNode signature = root.path("signature");
            // checksum = SHA256( concat(valores de signature.properties, relativos a 'data') + timestamp + secreto )
            StringBuilder concatenated = new StringBuilder();
            for (JsonNode property : signature.path("properties")) {
                JsonNode value = data;
                for (String segment : property.asText().split("\\.")) {
                    value = value.path(segment);
                }
                concatenated.append(value.asText());
            }
            concatenated.append(root.path("timestamp").asText());
            concatenated.append(eventsSecret);

            String computed = sha256Hex(concatenated.toString());
            String provided = signature.path("checksum").asText("").toLowerCase(Locale.ROOT);
            return MessageDigest.isEqual(
                    computed.getBytes(StandardCharsets.UTF_8),
                    provided.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            return false;
        }
    }

    private MerchantData fetchMerchant(String publicKey) {
        MerchantEnvelope resp = wompi.get()
                .uri("/merchants/{pub}", publicKey)
                .retrieve()
                .body(MerchantEnvelope.class);
        if (resp == null || resp.data() == null) {
            throw new IllegalStateException("No se pudo consultar el comercio en Wompi");
        }
        return resp.data();
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 no disponible", ex);
        }
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    // ---- DTOs del API de Wompi (solo los campos que usamos) ----
    @JsonIgnoreProperties(ignoreUnknown = true)
    private record BanksEnvelope(List<BankDto> data) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record BankDto(@JsonProperty("financial_institution_code") String code,
                           @JsonProperty("financial_institution_name") String name) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record MerchantEnvelope(MerchantData data) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record MerchantData(
            @JsonProperty("presigned_acceptance") PresignedAcceptance presignedAcceptance,
            @JsonProperty("presigned_personal_data_auth") PresignedAcceptance presignedPersonalDataAuth) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record PresignedAcceptance(@JsonProperty("acceptance_token") String acceptanceToken, String permalink) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record TxEnvelope(TxData data) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record TxData(String id, String status,
                          @JsonProperty("payment_method") TxPaymentMethod paymentMethod) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record TxPaymentMethod(TxExtra extra) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record TxExtra(@JsonProperty("async_payment_url") String asyncPaymentUrl) {
    }
}
