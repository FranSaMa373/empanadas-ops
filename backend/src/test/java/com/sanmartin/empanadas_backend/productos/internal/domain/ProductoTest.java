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
        assertThat(new Producto("  Jamón y queso ", null, 1).getNombre()).isEqualTo("Jamón y queso");
        assertThatThrownBy(() -> new Producto("  ", null, 1)).isInstanceOf(DatoInvalidoException.class);
        assertThatThrownBy(() -> new Producto("Carne", null, 1).rename(null, null)).isInstanceOf(DatoInvalidoException.class);
    }

    // ---------- S13, D6: short name and position in the comanda ----------

    @Test
    void el_nombre_corto_se_recorta_y_vacio_es_sin_nombre_corto() {
        assertThat(new Producto("Jamón y queso", "  JyQ ", 1).getNombreCorto()).isEqualTo("JyQ");
        assertThat(new Producto("Carne", "   ", 1).getNombreCorto()).isNull();
        assertThat(new Producto("Carne", "", 1).getNombreCorto()).isNull();
        assertThat(new Producto("Carne", null, 1).getNombreCorto()).isNull();
        // Exactly 12 letters (accents count as one) fit.
        assertThat(new Producto("Carne picante", " Carne picán ", 1).getNombreCorto()).isEqualTo("Carne picán");
        assertThat(new Producto("Carne picante", "Carne picant", 1).getNombreCorto()).isEqualTo("Carne picant");
    }

    @Test
    void el_nombre_corto_tiene_hasta_12_letras() {
        assertThatThrownBy(() -> new Producto("Carne picante", "Carne picante", 1))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("El nombre corto puede tener hasta 12 letras");
    }

    @Test
    void renombrar_cambia_nombre_y_nombre_corto_o_nada() {
        Producto producto = new Producto("Jamón y queso", "JyQ", 1);

        assertThatThrownBy(() -> producto.rename("Jamón", "Jamón y queso"))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("El nombre corto puede tener hasta 12 letras");
        assertThat(producto.getNombre()).isEqualTo("Jamón y queso");
        assertThat(producto.getNombreCorto()).isEqualTo("JyQ");

        producto.rename(" Jamón ", " J ");
        assertThat(producto.getNombre()).isEqualTo("Jamón");
        assertThat(producto.getNombreCorto()).isEqualTo("J");

        producto.rename("Jamón", "  ");
        assertThat(producto.getNombreCorto()).isNull();
    }

    @Test
    void el_orden_en_la_comanda_es_al_menos_1() {
        assertThat(new Producto("Carne", null, 3).getOrdenComanda()).isEqualTo(3);
        assertThatThrownBy(() -> new Producto("Carne", null, 0))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("El orden en la comanda debe ser al menos 1");

        Producto producto = new Producto("Carne", null, 3);
        producto.moveInComanda(1);
        assertThat(producto.getOrdenComanda()).isEqualTo(1);
        assertThatThrownBy(() -> producto.moveInComanda(0)).isInstanceOf(DatoInvalidoException.class);
        assertThat(producto.getOrdenComanda()).isEqualTo(1);
    }

    @Test
    void un_producto_nuevo_no_tiene_receta() {
        assertThat(new Producto("Carne", null, 1).getReceta()).isEmpty();
    }

    @Test
    void define_la_receta_con_rinde_e_ingredientes() {
        Producto producto = new Producto("Ciruela y panceta", null, 1);

        producto.defineReceta(1, List.of(linea(1, "1"), linea(2, "5")), AHORA);

        Receta receta = producto.getReceta().orElseThrow();
        assertThat(receta.getRinde()).isEqualTo(1);
        assertThat(receta.getIngredientes()).extracting(IngredienteReceta::getInsumoId).containsExactly(1L, 2L);
        assertThat(producto.getRecetaActualizadaEn()).isEqualTo(AHORA);
    }

    @Test
    void redefinir_actualiza_en_el_lugar_quita_y_agrega() {
        Producto producto = new Producto("Carne", null, 1);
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
        Producto producto = new Producto("Carne", null, 1);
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
        Producto producto = new Producto("Carne", null, 1);
        assertThatThrownBy(() -> producto.removeReceta(AHORA))
                .isInstanceOf(ConflictoException.class).hasMessage("El producto 'Carne' no tiene receta");

        producto.defineReceta(1, List.of(linea(1, "1")), AHORA);
        producto.removeReceta(AHORA);

        assertThat(producto.getReceta()).isEmpty();
    }

    @Test
    void un_producto_inactivo_no_cambia_su_receta() {
        Producto producto = new Producto("Carne", null, 1);
        producto.deactivate();

        assertThatThrownBy(() -> producto.defineReceta(1, List.of(linea(1, "1")), AHORA))
                .isInstanceOf(ConflictoException.class).hasMessage("El producto 'Carne' está inactivo");
        assertThatThrownBy(producto::deactivate).isInstanceOf(ConflictoException.class);
        producto.activate();
        assertThatThrownBy(producto::activate).isInstanceOf(ConflictoException.class);
    }
}
