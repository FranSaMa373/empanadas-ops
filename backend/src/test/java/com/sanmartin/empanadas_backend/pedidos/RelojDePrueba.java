package com.sanmartin.empanadas_backend.pedidos;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * A clock the order tests move by hand: pickup slots and the business day depend on "now", and a
 * suite run at 23:30 must not fail because 20:15 already passed.
 */
@TestConfiguration(proxyBeanMethods = false)
class RelojDePrueba {

    static final ZoneId ARGENTINA = ZoneId.of("America/Argentina/Buenos_Aires");

    @Bean
    @Primary
    Reloj relojDePrueba() {
        return new Reloj(ZoneOffset.UTC);
    }

    static final class Reloj extends Clock {

        private static volatile Instant ahora = Instant.parse("2026-11-20T23:02:00Z");
        private final ZoneId zona;

        Reloj(ZoneId zona) {
            this.zona = zona;
        }

        /** Local time in Buenos Aires. */
        void poner(LocalDateTime local) {
            ahora = local.atZone(ARGENTINA).toInstant();
        }

        @Override
        public ZoneId getZone() {
            return zona;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return new Reloj(zone);
        }

        @Override
        public Instant instant() {
            return ahora;
        }
    }
}
