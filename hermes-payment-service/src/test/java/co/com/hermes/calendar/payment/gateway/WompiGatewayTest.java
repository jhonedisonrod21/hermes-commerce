package co.com.hermes.calendar.payment.gateway;

import co.com.hermes.calendar.payment.webhook.WebhookEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifica que la firma de eventos (webhook) del {@link WompiGateway} implementa EXACTAMENTE el esquema
 * de Wompi, usando el ejemplo publicado en su documentación: checksum = SHA256(concat(valores de
 * signature.properties) + timestamp + secreto_de_eventos).
 */
class WompiGatewayTest {

    private final WompiGateway gateway = new WompiGateway(
            RestClient.builder(), "https://sandbox.wompi.co/v1", new ObjectMapper());

    // Concatenación DOCUMENTADA por Wompi (valores de properties + timestamp + secreto de eventos):
    //   "1234-1610641025-49201" + "APPROVED" + "4490000" + "1530291411" + secreto
    // El checksum LITERAL del ejemplo de la doc (3476DDA5…) es inconsistente con su propia cadena
    // (typo en la doc: SHA256 de esa cadena es 5A18EC5E…, comprobado con `sha256sum`). Aseveramos
    // contra el SHA256 real de la concatenación documentada, que es lo que valida el ALGORITMO
    // (orden de concatenación + función hash).
    private static final String DOC_SECRET = "prod_events_OcHnIzeBl5socpwByQ4hA52Em3USQ93Z";
    private static final String DOC_CHECKSUM = "5A18EC5E8FDB7DF463E9F94774CBA8F583BA21BD04A09CEFF2EA68A4BC0AEFBE";

    private byte[] event(String status, String checksum) {
        return ("""
            {
              "event": "transaction.updated",
              "data": { "transaction": {
                  "id": "1234-1610641025-49201",
                  "status": "%s",
                  "amount_in_cents": 4490000,
                  "reference": "ref-hermes"
              }},
              "signature": {
                  "properties": ["transaction.id","transaction.status","transaction.amount_in_cents"],
                  "checksum": "%s"
              },
              "timestamp": 1530291411
            }
            """.formatted(status, checksum)).getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void verifiesWompiChecksumFromDocExample() {
        assertThat(gateway.verifyWebhook(event("APPROVED", DOC_CHECKSUM), Map.of(), DOC_SECRET)).isTrue();
    }

    @Test
    void rejectsWrongEventsSecret() {
        assertThat(gateway.verifyWebhook(event("APPROVED", DOC_CHECKSUM), Map.of(), "prod_events_WRONG")).isFalse();
    }

    @Test
    void rejectsTamperedChecksum() {
        assertThat(gateway.verifyWebhook(event("APPROVED", "DEADBEEF"), Map.of(), DOC_SECRET)).isFalse();
    }

    @Test
    void mapsWompiStatusesToOutcome() {
        assertThat(gateway.parseWebhook(event("APPROVED", DOC_CHECKSUM)).outcome()).isEqualTo(WebhookEvent.Outcome.PAID);
        assertThat(gateway.parseWebhook(event("DECLINED", DOC_CHECKSUM)).outcome()).isEqualTo(WebhookEvent.Outcome.FAILED);
        assertThat(gateway.parseWebhook(event("VOIDED", DOC_CHECKSUM)).outcome()).isEqualTo(WebhookEvent.Outcome.FAILED);
        assertThat(gateway.parseWebhook(event("PENDING", DOC_CHECKSUM)).outcome()).isEqualTo(WebhookEvent.Outcome.PENDING);
    }

    @Test
    void parseUsesTransactionIdAsProviderReference() {
        WebhookEvent e = gateway.parseWebhook(event("APPROVED", DOC_CHECKSUM));
        assertThat(e.providerReference()).isEqualTo("1234-1610641025-49201");
        assertThat(e.eventId()).isEqualTo("1234-1610641025-49201:APPROVED");
    }
}
