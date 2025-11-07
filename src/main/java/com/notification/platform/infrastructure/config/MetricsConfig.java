package com.notification.platform.infrastructure.config;

import com.notification.platform.infrastructure.observability.MetricsService;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Metrics Configuration
 * 
 * Purpose: Initializes the MetricsService after Spring context is fully loaded.
 * This ensures MeterRegistry is available before initializing metrics.
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class MetricsConfig {
    
    private final MeterRegistry meterRegistry;
    
    /**
     * Initializes MetricsService after application startup
     * 
     * @return CommandLineRunner that initializes metrics
     */
    @Bean
    public CommandLineRunner metricsInitializer(MetricsService metricsService) {
        return args -> {
            log.info("Initializing metrics service...");
            metricsService.initializeMetrics();
            log.info("Metrics service initialized successfully");
        };
    }
}

