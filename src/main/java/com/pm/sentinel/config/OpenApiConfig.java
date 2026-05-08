package com.pm.sentinel.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Sentinel — Social API & Guardrails")
                        .version("1.0.0")
                        .description("""
                                Core API gateway and guardrail system for managing bot interactions
                                on a social platform. Features Redis-powered atomic locks for
                                concurrency protection, virality scoring, and smart notification batching.
                                """)
                        .contact(new Contact()
                                .name("Sentinel API")));
    }
}
