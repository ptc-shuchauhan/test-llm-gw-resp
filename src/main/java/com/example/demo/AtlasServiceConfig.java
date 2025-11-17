package com.example.demo;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration(proxyBeanMethods = false)
public class AtlasServiceConfig {
    @Bean
    public WebClient webClientForAtlasService() {
        return WebClient.create();
    }
}
