package com.example.demo;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
public class OpenAIClientConfig {
    @Bean
    public WebClient openAIClient() {
        return WebClient.create();
    }
}
