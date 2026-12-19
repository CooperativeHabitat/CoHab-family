package by.magofrays.configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfiguration {
    @Bean
    OpenAPI coHabOpenApi() {
        return new OpenAPI()
                .info(new Info().title("CoHab API")
                        .description("Пользователи, семьи, задачи и семейные роли"))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }

    @Bean
    OpenApiCustomizer publicAuthenticationOperations() {
        return api -> List.of("/api/v1/auth/login", "/api/v1/auth/registration", "/api/v1/auth/google", "/api/v1/auth/refresh")
                .forEach(path -> {
                    var item = api.getPaths().get(path);
                    if (item != null && item.getPost() != null) {
                        item.getPost().setSecurity(List.of());
                    }
                });
    }
}
