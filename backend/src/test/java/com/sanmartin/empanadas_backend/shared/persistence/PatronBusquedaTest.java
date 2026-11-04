package com.sanmartin.empanadas_backend.shared.persistence;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PatronBusquedaTest {

    @Test
    void envuelve_el_texto_para_buscar_por_contiene() {
        assertThat(PatronBusqueda.contiene("queso")).isEqualTo("%queso%");
    }

    @Test
    void ignora_mayusculas_y_espacios_de_los_costados() {
        assertThat(PatronBusqueda.contiene("  Queso Muzza ")).isEqualTo("%queso muzza%");
    }

    @Test
    void sin_texto_no_hay_filtro() {
        assertThat(PatronBusqueda.contiene(null)).isNull();
        assertThat(PatronBusqueda.contiene("   ")).isNull();
    }

    @Test
    void los_comodines_que_escribe_el_usuario_quedan_literales() {
        assertThat(PatronBusqueda.contiene("50%")).isEqualTo("%50\\%%");
        assertThat(PatronBusqueda.contiene("tapa_grande")).isEqualTo("%tapa\\_grande%");
        assertThat(PatronBusqueda.contiene("a\\b")).isEqualTo("%a\\\\b%");
    }
}
