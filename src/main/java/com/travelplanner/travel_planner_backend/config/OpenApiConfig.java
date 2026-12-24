package com.travelplanner.travel_planner_backend.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI travelPlannerOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Travel Planner Backend API")
                        .description("REST API documentation for the Travel Planner vehicle booking system.")
                        .version("v1"))
                .servers(List.of(new Server().url("/").description("Default Server URL")));
    }
}
