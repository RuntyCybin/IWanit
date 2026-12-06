package com.nicodev.iwanit.configuration;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiConfig {
  @Bean
  public ChatClient chatClient(ChatClient.Builder builder) {
    // Aquí puedes definir comportamientos por defecto si lo deseas
    return builder
        .defaultSystem("Eres un asistente de inteligencia artificial útil, preciso y conciso.")
        .build();
  }
}
