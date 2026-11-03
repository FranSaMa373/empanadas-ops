package com.sanmartin.empanadas_backend.shared.config;

import org.springframework.boot.validation.autoconfigure.ValidationConfigurationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
public class ValidationConfig {

    /**
     * @PastOrPresent / @FutureOrPresent read "now" from here instead of the JVM clock:
     * business dates are evaluated in Argentina's time zone and tests can fix the Clock.
     */
    @Bean
    ValidationConfigurationCustomizer clockProvider(Clock clock) {
        return configuration -> configuration.clockProvider(() -> clock.withZone(ClockConfig.ZONA_NEGOCIO));
    }
}
