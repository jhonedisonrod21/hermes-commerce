package co.com.hermes.calendar.payment.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI paymentServiceOpenAPI() {
        return new OpenAPI()
                .servers(List.of(
                        new Server().url("/payment").description("Via API Gateway"),
                        new Server().url("/").description("Acceso directo al servicio")))
                .info(new Info()
                        .title("Hermes Payment Service API")
                        .version("0.0.1")
                        .description("Registro de pagos de citas con confirmación asíncrona vía pasarela externa: "
                                + "checkout, webhook firmado e idempotente, y propagación (outbox) hacia scheduling."))
                .components(new Components()
                        .addSecuritySchemes("bearer-jwt", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT"))
                        // Firma HMAC del webhook de la pasarela (cabecera X-Payment-Signature).
                        .addSecuritySchemes("payment-signature", new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name("X-Payment-Signature")));
    }
}
