package com.revature.lms.content.demo;

import java.util.List;

import com.revature.lms.content.controller.ContentController;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** Swagger shows HTTP Basic only when the isolated demonstration accounts are enabled. */
@Configuration(proxyBeanMethods = false)
@Profile("dev & m3-demo & !prod & !stage")
class DemoOpenApi {

    @Bean
    OpenAPI m3DemoOpenApi() {
        return new OpenAPI().components(new Components().addSecuritySchemes("m3DemoBasic",
                new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("basic")));
    }

    @Bean
    OperationCustomizer m3DemoOperations() {
        return (operation, handler) -> {
            if (handler.getBeanType() == ContentController.class) {
                operation.setSecurity(List.of(
                        new io.swagger.v3.oas.models.security.SecurityRequirement().addList("m3DemoBasic")));
            }
            return operation;
        };
    }
}
