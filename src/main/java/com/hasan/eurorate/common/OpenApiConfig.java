package com.hasan.eurorate.common;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI eurorateOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("EuroRate API")
                        .version("v1.0.0")
                        .description("ECB euro reference exchange rates: latest, by date, history and conversion.")
                        .contact(new Contact().name("Md Hasanuzzaman").url("https://github.com/hasan082")))
                .addServersItem(new Server().url("http://localhost:8080").description("Local"));
    }
}