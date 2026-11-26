package com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Key derivation of the login limiter: IPv4 per address, IPv6 per /64 (one client
 * usually owns a whole /64 and could rotate through it to dodge the limit).
 */
class LimiteIntentosLoginTest {

    @Test
    void ipv4_se_usa_tal_cual() {
        assertThat(LimiteIntentosLogin.clave("203.0.113.7")).isEqualTo("203.0.113.7");
        assertThat(LimiteIntentosLogin.clave("203.0.113.8")).isNotEqualTo(LimiteIntentosLogin.clave("203.0.113.7"));
    }

    @Test
    void ipv6_del_mismo_64_comparten_clave() {
        String a = LimiteIntentosLogin.clave("2001:db8:1:2:aaaa:bbbb:cccc:dddd");
        String b = LimiteIntentosLogin.clave("2001:db8:1:2::1");
        String c = LimiteIntentosLogin.clave("2001:0db8:0001:0002:ffff:ffff:ffff:ffff");

        assertThat(a).isEqualTo("2001:db8:1:2::/64").isEqualTo(b).isEqualTo(c);
    }

    @Test
    void ipv6_de_otro_64_tienen_otra_clave() {
        assertThat(LimiteIntentosLogin.clave("2001:db8:1:3::1"))
                .isNotEqualTo(LimiteIntentosLogin.clave("2001:db8:1:2::1"));
    }

    @Test
    void ipv6_con_zona_usa_el_prefijo() {
        assertThat(LimiteIntentosLogin.clave("fe80::1%eth0")).isEqualTo("fe80:0:0:0::/64");
    }

    @Test
    void ipv4_mapeada_en_ipv6_cuenta_como_la_ipv4() {
        assertThat(LimiteIntentosLogin.clave("::ffff:203.0.113.7")).isEqualTo("203.0.113.7");
    }

    @Test
    void un_valor_que_no_es_ip_se_usa_tal_cual() {
        assertThat(LimiteIntentosLogin.clave("no-es-una-ip")).isEqualTo("no-es-una-ip");
        assertThat(LimiteIntentosLogin.clave("zz::zz")).isEqualTo("zz::zz");
    }

    @Test
    void rotar_direcciones_ipv6_del_mismo_64_no_esquiva_el_bloqueo() {
        LimiteIntentosLogin limite = new LimiteIntentosLogin(
                Clock.fixed(Instant.parse("2026-01-01T12:00:00Z"), ZoneOffset.UTC));
        for (int i = 1; i <= LimiteIntentosLogin.MAX_FALLOS; i++) {
            limite.registrarFallo("2001:db8:1:2::" + Integer.toHexString(i));
        }

        assertThat(limite.bloqueo("2001:db8:1:2::ffff")).isPresent();
        assertThat(limite.bloqueo("2001:db8:1:3::1")).isEmpty();
        assertThat(limite.bloqueo("203.0.113.7")).isEmpty();
    }
}
