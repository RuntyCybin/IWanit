package com.nicodev.iwanit.configuration;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.nicodev.iwanit.service.AiTools;

@Configuration
public class AiConfig {
  @Bean
  ChatClient chatClient(ChatClient.Builder builder, AiTools aiTools) {
    return builder
        .defaultSystem("""
            Eres un asistente útil para una marketplace de Spring AI.
            Responde siempre en español, de forma clara y concisa.
            """)
        .defaultTools(aiTools)
        // Registra en DEBUG cada petición/respuesta (ver application.properties)
        .defaultAdvisors(new SimpleLoggerAdvisor())
        .build();
  }
}
