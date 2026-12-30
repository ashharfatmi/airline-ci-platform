package com.airline.ci.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("ai.gemini")
public record GeminiProperties(String apiKey, String model, long timeoutMs) {
}
