package io.superfans.meridian.common.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI meridianOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Meridian API")
                        .description("Usage metering and billing subsystem")
                        .version("v1.0.0")
                        .contact(new Contact()
                                .name("Meridian Team")));
    }
}