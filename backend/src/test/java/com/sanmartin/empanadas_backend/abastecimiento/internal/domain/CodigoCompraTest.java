package com.sanmartin.empanadas_backend.abastecimiento.internal.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CodigoCompraTest {

    @Test
    void el_numero_se_muestra_con_prefijo_y_sin_ceros() {
        assertThat(CodigoCompra.de(12).formato()).isEqualTo("CO-12");
        assertThat(CodigoCompra.de(1).formato()).isEqualTo("CO-1");
        assertThat(CodigoCompra.de(123456).formato()).isEqualTo("CO-123456");
    }

    @Test
    void un_codigo_debe_ser_positivo() {
        assertThatThrownBy(() -> CodigoCompra.de(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CodigoCompra.de(-3)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"CO-12", "co-12", " CO-12 ", "Co-12", "12", " 12 ", "CO-012", "000012"})
    void se_reconoce_el_texto_de_un_codigo(String texto) {
        assertThat(CodigoCompra.parse(texto)).contains(CodigoCompra.de(12));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "CO-", "CO-x", "-3", "CO-0", "0", "CO--3", "CO 12", "CO-12a", "12.5", "Diarco",
            "CO-99999999999999999999", "CA-12", "CO-+12", "+12"})
    void lo_que_no_es_un_codigo_no_se_reconoce(String texto) {
        assertThat(CodigoCompra.parse(texto)).isEmpty();
    }

    @Test
    void ida_y_vuelta() {
        CodigoCompra codigo = CodigoCompra.de(4321);
        assertThat(CodigoCompra.parse(codigo.formato())).contains(codigo);
        assertThat(codigo.numero()).isEqualTo(4321);
    }
}
