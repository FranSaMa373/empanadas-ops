package com.sanmartin.empanadas_backend.abastecimiento.internal.domain;

import com.sanmartin.empanadas_backend.abastecimiento.UnidadBase;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CompraTest {

    private static Insumo insumo(long id, String nombre, UnidadBase unidad) {
        Insumo insumo = new Insumo(nombre, unidad);
        // The id is assigned by the database; set it here so duplicate detection can compare ids.
        ReflectionTestUtils.setField(insumo, "id", id);
        return insumo;
    }

    private static Compra compra() {
        return Compra.nueva(1, LocalDate.of(2026, 11, 3), "Mayorista", OrigenCompra.MANUAL, 1L);
    }

    @Test
    void un_reemplazo_hereda_el_codigo_y_apunta_a_la_original() {
        Compra original = Compra.nueva(12, LocalDate.of(2026, 11, 3), "Mayorista", OrigenCompra.MANUAL, 1L);
        ReflectionTestUtils.setField(original, "id", 40L);
        original.anular();

        Compra reemplazo = Compra.reemplazoDe(original, LocalDate.of(2026, 11, 3), "Mayorista", OrigenCompra.MANUAL, 1L);

        assertThat(reemplazo.getCodigo()).isEqualTo(12);
        assertThat(reemplazo.getReemplazaA()).isEqualTo(40L);
    }

    @Test
    void no_se_puede_reemplazar_una_compra_vigente() {
        Compra vigente = compra();
        assertThatThrownBy(() -> Compra.reemplazoDe(vigente, LocalDate.of(2026, 11, 3), null, OrigenCompra.MANUAL, 1L))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void una_compra_nueva_no_tiene_total() {
        assertThat(compra().getTotalCentavos()).isZero();
    }

    @Test
    void cada_item_agregado_suma_su_costo_al_total() {
        Compra compra = compra();

        compra.addItem(insumo(1, "Queso", UnidadBase.GRAMO), BigDecimal.ONE, UnidadCompra.KILOGRAMO, 1_000_000);
        assertThat(compra.getTotalCentavos()).isEqualTo(1_000_000);

        compra.addItem(insumo(2, "Tapas", UnidadBase.UNIDAD), new BigDecimal("15"), UnidadCompra.UNIDAD, 1_500_000);
        assertThat(compra.getTotalCentavos()).isEqualTo(2_500_000);
    }

    @Test
    void un_item_rechazado_no_cambia_el_total() {
        Compra compra = compra();
        Insumo queso = insumo(1, "Queso", UnidadBase.GRAMO);
        compra.addItem(queso, BigDecimal.ONE, UnidadCompra.KILOGRAMO, 1_000_000);

        assertThatThrownBy(() -> compra.addItem(queso, BigDecimal.ONE, UnidadCompra.KILOGRAMO, 500_000))
                .isInstanceOf(DatoInvalidoException.class);
        assertThatThrownBy(() -> compra.addItem(insumo(2, "Aceite", UnidadBase.MILILITRO), BigDecimal.ONE, UnidadCompra.KILOGRAMO, 500_000))
                .isInstanceOf(DatoInvalidoException.class);

        assertThat(compra.getTotalCentavos()).isEqualTo(1_000_000);
        assertThat(compra.getItems()).hasSize(1);
    }

    // ---------- isSameAs: an edit without changes ----------

    private static final LocalDate FECHA = LocalDate.of(2026, 11, 3);
    private static final Insumo QUESO = insumo(1, "Queso", UnidadBase.GRAMO);
    private static final Insumo TAPAS = insumo(2, "Tapas", UnidadBase.UNIDAD);

    private static Compra ticket(LocalDate fecha, String proveedor) {
        return Compra.nueva(7, fecha, proveedor, OrigenCompra.MANUAL, 1L);
    }

    private static Compra quesoYTapas(String proveedor, long costoQueso) {
        Compra c = ticket(FECHA, proveedor);
        c.addItem(QUESO, BigDecimal.ONE, UnidadCompra.KILOGRAMO, costoQueso);
        c.addItem(TAPAS, new BigDecimal("15"), UnidadCompra.UNIDAD, 1_500_000);
        return c;
    }

    @Test
    void misma_fecha_proveedor_e_items_es_la_misma_compra() {
        assertThat(quesoYTapas("Mayorista", 1_000_000).isSameAs(quesoYTapas("Mayorista", 1_000_000))).isTrue();
    }

    @Test
    void el_orden_de_los_items_no_importa() {
        Compra alReves = ticket(FECHA, "Mayorista");
        alReves.addItem(TAPAS, new BigDecimal("15"), UnidadCompra.UNIDAD, 1_500_000);
        alReves.addItem(QUESO, BigDecimal.ONE, UnidadCompra.KILOGRAMO, 1_000_000);

        assertThat(quesoYTapas("Mayorista", 1_000_000).isSameAs(alReves)).isTrue();
    }

    @Test
    void la_cantidad_se_compara_en_unidad_base_sin_importar_la_escala() {
        Compra enGramos = ticket(FECHA, "Mayorista");
        enGramos.addItem(QUESO, new BigDecimal("1000.00"), UnidadCompra.GRAMO, 1_000_000);
        enGramos.addItem(TAPAS, new BigDecimal("15.0"), UnidadCompra.UNIDAD, 1_500_000);

        assertThat(quesoYTapas("Mayorista", 1_000_000).isSameAs(enGramos)).isTrue();
    }

    @Test
    void el_proveedor_se_compara_normalizado() {
        assertThat(quesoYTapas("Mayorista", 1_000_000).isSameAs(quesoYTapas("  Mayorista ", 1_000_000))).isTrue();
        assertThat(quesoYTapas(null, 1_000_000).isSameAs(quesoYTapas("   ", 1_000_000))).isTrue();
        assertThat(quesoYTapas("Mayorista", 1_000_000).isSameAs(quesoYTapas("mayorista", 1_000_000))).isFalse();
        assertThat(quesoYTapas("Mayorista", 1_000_000).isSameAs(quesoYTapas(null, 1_000_000))).isFalse();
    }

    @Test
    void un_costo_distinto_es_otra_compra() {
        assertThat(quesoYTapas("Mayorista", 1_000_000).isSameAs(quesoYTapas("Mayorista", 1_000_001))).isFalse();
    }

    @Test
    void otra_fecha_otra_cantidad_u_otros_items_es_otra_compra() {
        Compra base = quesoYTapas("Mayorista", 1_000_000);

        Compra otraFecha = ticket(FECHA.minusDays(1), "Mayorista");
        otraFecha.addItem(QUESO, BigDecimal.ONE, UnidadCompra.KILOGRAMO, 1_000_000);
        otraFecha.addItem(TAPAS, new BigDecimal("15"), UnidadCompra.UNIDAD, 1_500_000);
        assertThat(base.isSameAs(otraFecha)).isFalse();

        Compra otraCantidad = ticket(FECHA, "Mayorista");
        otraCantidad.addItem(QUESO, new BigDecimal("1.5"), UnidadCompra.KILOGRAMO, 1_000_000);
        otraCantidad.addItem(TAPAS, new BigDecimal("15"), UnidadCompra.UNIDAD, 1_500_000);
        assertThat(base.isSameAs(otraCantidad)).isFalse();

        Compra sinTapas = ticket(FECHA, "Mayorista");
        sinTapas.addItem(QUESO, BigDecimal.ONE, UnidadCompra.KILOGRAMO, 1_000_000);
        assertThat(base.isSameAs(sinTapas)).isFalse();
        assertThat(sinTapas.isSameAs(base)).isFalse();

        Compra otroInsumo = ticket(FECHA, "Mayorista");
        otroInsumo.addItem(QUESO, BigDecimal.ONE, UnidadCompra.KILOGRAMO, 1_000_000);
        otroInsumo.addItem(insumo(3, "Cebolla", UnidadBase.UNIDAD), new BigDecimal("15"), UnidadCompra.UNIDAD, 1_500_000);
        assertThat(base.isSameAs(otroInsumo)).isFalse();
    }
}
