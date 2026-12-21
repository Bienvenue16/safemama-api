package safemama.common.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration OpenAPI 3 / Swagger UI.
 * Déclare les métadonnées de l'API et le schéma d'authentification Bearer JWT
 * afin de tester les endpoints protégés directement depuis Swagger UI.
 */
@Configuration
public class OpenApiConfig {

    private static final String BEARER_SCHEME_NAME = "bearerAuth";

    @Bean
    public OpenAPI safeMamaOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("SafeMama.AI API")
                        .version("1.0.0")
                        .description("API REST de la plateforme SafeMama.AI — accompagnement organisationnel de la grossesse et du suivi préventif."))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME_NAME))
                .components(new Components()
                        .addSecuritySchemes(BEARER_SCHEME_NAME, new SecurityScheme()
                                .name(BEARER_SCHEME_NAME)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }
}