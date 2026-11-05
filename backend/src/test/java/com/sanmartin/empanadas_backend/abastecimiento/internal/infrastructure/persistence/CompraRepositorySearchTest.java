package com.sanmartin.empanadas_backend.abastecimiento.internal.infrastructure.persistence;

import com.sanmartin.empanadas_backend.TestcontainersConfiguration;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.AbastecimientoService;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.command.RegistrarCompra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.query.CompraResumen;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.query.OrdenCompra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.OrigenCompra;
import com.sanmartin.empanadas_backend.abastecimiento.UnidadBase;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.UnidadCompra;
import com.sanmartin.empanadas_backend.shared.persistence.PatronBusqueda;
import com.sanmartin.empanadas_backend.usuarios.Rol;
import com.sanmartin.empanadas_backend.usuarios.internal.domain.Usuario;
import com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.persistence.UsuarioRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Exercises the paged search against a real Postgres: filters, nulls, replaced versions, paging. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CompraRepositorySearchTest {

    private static final LocalDate HOY = LocalDate.now(ZoneId.of("America/Argentina/Buenos_Aires"));

    @Autowired AbastecimientoService service;
    @Autowired CompraRepository compras;
    @Autowired UsuarioRepository usuarios;
    @Autowired JdbcTemplate jdbc;

    private long usuarioId;
    private long queso;
    private long tapas;

    @BeforeEach
    void setUp() {
        limpiar();
        Usuario u = new Usuario();
        u.setNombre("Dueño");
        u.setEmail("duenio@search.test");
        u.setPasswordHash("unused");
        u.setRol(Rol.DUENIO);
        usuarioId = usuarios.save(u).getId();
        queso = service.crearInsumo("Queso muzzarella", UnidadBase.GRAMO).getId();
        tapas = service.crearInsumo("Tapas", UnidadBase.UNIDAD).getId();
    }

    @AfterEach
    void limpiar() {
        jdbc.update("DELETE FROM compra_item");
        jdbc.update("DELETE FROM compra");
        jdbc.update("DELETE FROM insumo");
        usuarios.findByEmail("duenio@search.test").ifPresent(usuarios::delete);
    }

    private RegistrarCompra compra(LocalDate fecha, String proveedor, long insumoId, long costo) {
        UnidadCompra unidad = insumoId == queso ? UnidadCompra.KILOGRAMO : UnidadCompra.UNIDAD;
        return new RegistrarCompra(fecha, proveedor, OrigenCompra.MANUAL, usuarioId,
                List.of(new RegistrarCompra.Linea(insumoId, BigDecimal.ONE, unidad, costo)));
    }

    private Page<CompraResumen> buscar(Boolean anulada, LocalDate desde, LocalDate hasta, String patron) {
        return compras.search(anulada, desde, hasta, null, patron, PageRequest.of(0, 20, OrdenCompra.POR_DEFECTO.sort()));
    }

    @Test
    void sin_filtros_trae_vigentes_y_anuladas_pero_nunca_versiones_reemplazadas() {
        long editada = service.registrarCompra(compra(HOY, "Diarco", queso, 1_000_000)).id();
        long reemplazo = service.corregirCompra(editada, compra(HOY, "Diarco", queso, 1_100_000)).id();
        long anulada = service.registrarCompra(compra(HOY, "Almacén", tapas, 50_000)).id();
        service.anularCompra(anulada, usuarioId);

        assertThat(buscar(null, null, null, null).getContent())
                .extracting(CompraResumen::id).containsExactlyInAnyOrder(reemplazo, anulada);
    }

    @Test
    void filtra_por_estado() {
        long editada = service.registrarCompra(compra(HOY, "Diarco", queso, 1_000_000)).id();
        long reemplazo = service.corregirCompra(editada, compra(HOY, "Diarco", queso, 1_100_000)).id();
        long anulada = service.registrarCompra(compra(HOY, "Almacén", tapas, 50_000)).id();
        service.anularCompra(anulada, usuarioId);

        assertThat(buscar(false, null, null, null).getContent()).extracting(CompraResumen::id).containsExactly(reemplazo);
        // The edited original is voided too, but it was replaced, not voided on purpose.
        assertThat(buscar(true, null, null, null).getContent()).extracting(CompraResumen::id).containsExactly(anulada);
    }

    @Test
    void filtra_por_rango_de_fechas() {
        service.registrarCompra(compra(HOY.minusDays(10), "Diarco", queso, 1_000_000));
        long enRango = service.registrarCompra(compra(HOY.minusDays(3), "Diarco", queso, 1_000_000)).id();
        service.registrarCompra(compra(HOY, "Diarco", queso, 1_000_000));

        assertThat(buscar(null, HOY.minusDays(5), HOY.minusDays(1), null).getContent())
                .extracting(CompraResumen::id).containsExactly(enRango);
    }

    @Test
    void busca_por_proveedor_o_por_nombre_de_insumo_sin_importar_mayusculas() {
        long deDiarco = service.registrarCompra(compra(HOY, "Mayorista Diarco", tapas, 50_000)).id();
        long conQueso = service.registrarCompra(compra(HOY, null, queso, 1_000_000)).id();

        assertThat(buscar(null, null, null, "%diarco%").getContent()).extracting(CompraResumen::id).containsExactly(deDiarco);
        assertThat(buscar(null, null, null, "%muzza%").getContent()).extracting(CompraResumen::id).containsExactly(conQueso);
    }

    @Test
    void un_porcentaje_escrito_por_el_usuario_se_busca_literal_y_no_como_comodin() {
        long conDescuento = service.registrarCompra(compra(HOY, "Oferta 50% off", tapas, 50_000)).id();
        service.registrarCompra(compra(HOY, "Oferta 500 unidades", tapas, 50_000));

        assertThat(buscar(null, null, null, PatronBusqueda.contiene("50%")).getContent())
                .extracting(CompraResumen::id).containsExactly(conDescuento);
    }

    @Test
    void el_resumen_trae_total_y_cantidad_de_items_sin_cargarlos() {
        var cmd = new RegistrarCompra(HOY, "Diarco", OrigenCompra.MANUAL, usuarioId, List.of(
                new RegistrarCompra.Linea(queso, BigDecimal.ONE, UnidadCompra.KILOGRAMO, 1_000_000L),
                new RegistrarCompra.Linea(tapas, new BigDecimal("15"), UnidadCompra.UNIDAD, 1_500_000L)));
        service.registrarCompra(cmd);

        CompraResumen r = buscar(null, null, null, null).getContent().getFirst();
        assertThat(r.totalCentavos()).isEqualTo(2_500_000);
        assertThat(r.cantidadItems()).isEqualTo(2);
        assertThat(r.proveedor()).isEqualTo("Diarco");
    }

    @Test
    void pagina_con_total_de_resultados_y_ordena_por_fecha_mas_nueva() {
        for (int i = 0; i < 5; i++) {
            service.registrarCompra(compra(HOY.minusDays(i), "Diarco", queso, 1_000_000 + i));
        }

        Page<CompraResumen> primera = compras.search(null, null, null, null, null, PageRequest.of(0, 2, OrdenCompra.POR_DEFECTO.sort()));
        Page<CompraResumen> ultima = compras.search(null, null, null, null, null, PageRequest.of(2, 2, OrdenCompra.POR_DEFECTO.sort()));

        assertThat(primera.getTotalElements()).isEqualTo(5);
        assertThat(primera.getTotalPages()).isEqualTo(3);
        assertThat(primera.getContent()).extracting(CompraResumen::fecha).containsExactly(HOY, HOY.minusDays(1));
        assertThat(ultima.getContent()).extracting(CompraResumen::fecha).containsExactly(HOY.minusDays(4));
    }
}
