package com.performancemeter.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI performanceMeterOpenApi() {
        return new OpenAPI()
                .info(new Info().title("Performance Meter API").version("v1")
                        .description("Digital Balanced Scorecard: import dati, calcolo deterministico dei KPI (tesi Randazzo), "
                                + "semafori, DuPont, previsione ML a 12 mesi con spiegazione per driver, What-If e raccomandazioni."))
                .components(new Components().addSecuritySchemes("basic",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("basic")))
                .addSecurityItem(new SecurityRequirement().addList("basic"));
    }
}
