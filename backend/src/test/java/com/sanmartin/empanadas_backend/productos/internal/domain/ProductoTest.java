package com.sanmartin.empanadas_backend.productos.internal.domain;

import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductoTest {

    private static final Instant AHORA = Instant.parse("2026-11-04T18:00:00Z");

    private static LineaReceta linea(long insumoId, String cantidad) {
        return new LineaReceta(insumoId, new BigDecimal(cantidad));
    }

    @Test
    void el_nombre_es_obligatorio_y_se_normaliza() {
        assertThat(new Producto("  Jamón y queso ").getNombre()).isEqualTo("Jamón y queso");
        assertThatThrownBy(() -> new Producto("  ")).isInstanceOf(DatoInvalidoException.class);
        assertThatThrownBy(() -> new Producto("Carne").rename(null)).isInstanceOf(DatoInvalidoException.class);
    }

    @Test
    void un_producto_nuevo_no_tiene_receta() {
        assertThat(new Producto("Carne").getReceta()).isEmpty();
    }

    @Test
    void define_la_receta_con_rinde_e_ingredientes() {
        Producto producto = new Producto("Ciruela y panceta");

        producto.defineReceta(1, List.of(linea(1, "1"), linea(2, "5")), AHORA);

        Receta receta = producto.getReceta().orElseThrow();
        assertThat(receta.getRinde()).isEqualTo(1);
        assertThat(receta.getIngredientes()).extracting(IngredienteReceta::getInsumoId).containsExactly(1L, 2L);
        assertThat(producto.getRecetaActualizadaEn()).isEqualTo(AHORA);
    }

    @Test
    void redefinir_actualiza_en_el_lugar_quita_y_agrega() {
        Producto producto = new Producto("Carne");
        producto.defineReceta(1, List.of(linea(1, "1"), linea(2, "100")), AHORA);
        IngredienteReceta queso = producto.getReceta().orElseThrow().getIngredientes().get(1);

        producto.defineReceta(12, List.of(linea(2, "50"), linea(3, "5")), AHORA.plusSeconds(60));

        Receta receta = producto.getReceta().orElseThrow();
        assertThat(receta.getRinde()).isEqualTo(12);
        assertThat(receta.getIngredientes()).extracting(IngredienteReceta::getInsumoId).containsExactly(2L, 3L);
        // Same row for the same supply: no delete + insert that would hit the unique constraint.
        assertThat(receta.getIngredientes().getFirst()).isSameAs(queso);
        assertThat(queso.getCantidad()).isEqualByComparingTo("50");
        assertThat(producto.getRecetaActualizadaEn()).isEqualTo(AHORA.plusSeconds(60));
    }

    @Test
    void la_receta_rechaza_datos_invalidos_sin_cambiar_nada() {
        Producto producto = new Producto("Carne");
        producto.defineReceta(1, List.of(linea(1, "1")), AHORA);

        assertThatThrownBy(() -> producto.defineReceta(0, List.of(linea(1, "1")), AHORA))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("El rinde debe ser al menos 1");
        assertThatThrownBy(() -> producto.defineReceta(1, List.of(), AHORA))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("La receta debe tener al menos un ingrediente");
        assertThatThrownBy(() -> producto.defineReceta(1, List.of(linea(2, "0")), AHORA))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("La cantidad debe ser mayor a cero");
        assertThatThrownBy(() -> producto.defineReceta(1, List.of(linea(2, "1"), linea(2, "3")), AHORA))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("Un insumo aparece más de una vez en la receta");

        Receta receta = producto.getReceta().orElseThrow();
        assertThat(receta.getRinde()).isEqualTo(1);
        assertThat(receta.getIngredientes()).extracting(IngredienteReceta::getInsumoId).containsExactly(1L);
    }

    @Test
    void quitar_la_receta() {
        Producto producto = new Producto("Carne");
        assertThatThrownBy(() -> producto.removeReceta(AHORA))
                .isInstanceOf(ConflictoException.class).hasMessage("El producto 'Carne' no tiene receta");

        producto.defineReceta(1, List.of(linea(1, "1")), AHORA);
        producto.removeReceta(AHORA);

        assertThat(producto.getReceta()).isEmpty();
    }

    @Test
    void un_producto_inactivo_no_cambia_su_receta() {
        Producto producto = new Producto("Carne");
        producto.deactivate();

        assertThatThrownBy(() -> producto.defineReceta(1, List.of(linea(1, "1")), AHORA))
                .isInstanceOf(ConflictoException.class).hasMessage("El producto 'Carne' está inactivo");
        assertThatThrownBy(producto::deactivate).isInstanceOf(ConflictoException.class);
        producto.activate();
        assertThatThrownBy(producto::activate).isInstanceOf(ConflictoException.class);
    }
}
