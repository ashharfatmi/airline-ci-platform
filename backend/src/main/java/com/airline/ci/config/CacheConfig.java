package com.airline.ci.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.Objects;

@Configuration
public class CacheConfig {
    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager manager = new CaffeineCacheManager();
        Caffeine<Object, Object> caffeine = Objects.requireNonNull(
                Caffeine.newBuilder().expireAfterWrite(Duration.ofMinutes(5)),
                "Caffeine cache builder must not be null");
        manager.setCaffeine(caffeine);
        return manager;
    }
}
