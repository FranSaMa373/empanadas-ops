package com.sanmartin.empanadas_backend.demo;

import org.junit.jupiter.api.Test;

import java.time.Clock;

import static org.assertj.core.api.Assertions.assertThatCode;

/** A demo load that fails is logged and the app keeps starting (S2). */
class CargaDemoFallaTest {

    @Test
    void un_error_al_cargar_no_corta_el_arranque() {
        CargaDemo carga = new CargaDemo(() -> {
            throw new IllegalStateException("la base no responde");
        }, null, null, Clock.systemUTC());

        assertThatCode(carga::alEstarLista).doesNotThrowAnyException();
    }
}
