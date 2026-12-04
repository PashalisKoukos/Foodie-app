package gr.dit.hua.Foodie.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.models.GroupedOpenApi;

/**
 * OpenAPI (Swagger) configuration.
 */
@Configuration
public class OpenApiConfig {

    /**
     * Defines API metadata and the bearer JWT security scheme shown in Swagger UI.
     *
     * @return the shared OpenAPI definition
     */
    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Street Food API")
                        .version("v1")
                        .description("REST API for restaurant discovery, order management, courier tracking, and integrations.")
                )
                .components(new Components()
                        .addSecuritySchemes("BearerAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                        )
                )
                .addSecurityItem(new SecurityRequirement().addList("BearerAuth"));
    }

    /**
     * Groups versioned REST endpoints into the {@code api} Swagger section.
     *
     * @return the grouped OpenAPI definition
     */
    @Bean
    public GroupedOpenApi groupedOpenApi() {
        return GroupedOpenApi.builder()
                .group("api")
                .packagesToScan("gr.dit.hua.Foodie.web.rest")
                .pathsToMatch("/api/v1/**")
                .build();
    }
}
