package com.architecture.capstone.infrastructure.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** OpenAPI 3.0 metadata shown at /swagger-ui.html and exported to docs/openapi/contract.json. */
@Configuration
public class OpenApiConfiguration {

    @Bean
    public OpenAPI foodDeliveryOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Food Delivery & Kitchen Routing API")
                .version("1.0.0")
                .description("ICSI304 capstone: place food orders, route them to kitchen stations, "
                        + "track preparation and courier hand-over.")
                .contact(new Contact().name("ICSI304 Student"))
                .license(new License().name("Academic use")));
    }
}
