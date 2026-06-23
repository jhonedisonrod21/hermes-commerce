package co.com.hermes.calendar.payment.gateway;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Institución financiera (banco) disponible para PSE. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record FinancialInstitution(String code, String name) {
}
