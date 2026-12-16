package com.nicodev.iwanit.configuration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.stripe.StripeClient;

@Configuration
public class StripeConfig {

  // Secret key (sk_test_... / sk_live_...), only used by the backend
  @Bean
  StripeClient stripeClient(@Value("${stripe.api.key}") String apiKey) {
    return new StripeClient(apiKey);
  }
}
