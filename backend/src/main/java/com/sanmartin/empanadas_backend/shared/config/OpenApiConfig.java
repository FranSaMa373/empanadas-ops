package com.sanmartin.empanadas_backend.shared.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

    @Bean
    OpenAPI empanadasOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Empanadas Ops API")
                .version("v1")
                .description("API del sistema de pedidos de la casa de empanadas."));
    }
}