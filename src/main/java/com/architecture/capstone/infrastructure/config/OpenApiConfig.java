package com.architecture.capstone.infrastructure.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI damOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Digital Asset Management & Media Vault API")
                .version("1.0.0")
                .description("Upload, review, publish and archive media assets. ICSI304 capstone."));
    }
}
