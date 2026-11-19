package com.sanmartin.empanadas_backend.abastecimiento.internal.application;

import com.sanmartin.empanadas_backend.TestcontainersConfiguration;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.command.RegistrarCompra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.query.CompraDetalle;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.query.CompraResumen;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.query.EstadoCompra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.query.FiltrosCompra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.query.OrdenCompra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.OrigenCompra;
import com.sanmartin.empanadas_backend.abastecimiento.UnidadBase;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.UnidadCompra;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import com.sanmartin.empanadas_backend.shared.exception.NoEncontradoException;
import com.sanmartin.empanadas_backend.shared.persistence.Pagina;
import com.sanmartin.empanadas_backend.usuarios.Rol;
import com.sanmartin.empanadas_backend.usuarios.internal.domain.Usuario;
import com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.persistence.UsuarioRepository;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** listCompras / getCompra through the service: paging limits, default status, detail. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AbastecimientoServiceQueryTest {

    private static final LocalDate HOY = LocalDate.now(ZoneId.of("America/Argentina/Buenos_Aires"));

    @Autowired AbastecimientoService service;
    @Autowired UsuarioRepository usuarios;
    @Autowired JdbcTemplate jdbc;

    private long usuarioId;
    private long queso;

    @BeforeEach
    void setUp() {
        limpiar();
        Usuario u = new Usuario();
        u.setNombre("Dueño");
        u.setEmail("duenio@query.test");
        u.setPasswordHash("unused");
        u.setRol(Rol.DUENIO);
        usuarioId = usuarios.save(u).getId();
        queso = service.crearInsumo("Queso", UnidadBase.GRAMO).getId();
    }

    @AfterEach
    void limpiar() {
        jdbc.update("DELETE FROM compra_item");
        jdbc.update("DELETE FROM compra");
        jdbc.update("DELETE FROM insumo");
        usuarios.findByEmail("duenio@query.test").ifPresent(usuarios::delete);
    }

    private long comprar(BigDecimal kilos, long costo) {
        return service.registrarCompra(new RegistrarCompra(HOY, "Diarco", OrigenCompra.MANUAL, usuarioId,
                List.of(new RegistrarCompra.Linea(queso, kilos, UnidadCompra.KILOGRAMO, costo)))).id();
    }

    @Test
    void un_tamanio_de_pagina_por_encima_del_maximo_se_rechaza() {
        assertThatThrownBy(() -> service.listCompras(FiltrosCompra.ninguno(), OrdenCompra.POR_DEFECTO, 0, 101))
                .isInstanceOf(ConstraintViolationException.class)
                .hasMessageContaining("no puede superar 100");
    }

    @Test
    void una_pagina_negativa_o_un_tamanio_cero_se_rechazan() {
        assertThatThrownBy(() -> service.listCompras(FiltrosCompra.ninguno(), OrdenCompra.POR_DEFECTO, -1, 20))
                .isInstanceOf(ConstraintViolationException.class);
        assertThatThrownBy(() -> service.listCompras(FiltrosCompra.ninguno(), OrdenCompra.POR_DEFECTO, 0, 0))
                .isInstanceOf(ConstraintViolationException.class);
    }

    @Test
    void el_maximo_exacto_se_acepta() {
        assertThat(service.listCompras(FiltrosCompra.ninguno(), OrdenCompra.POR_DEFECTO, 0, AbastecimientoService.TAMANIO_PAGINA_MAXIMO)
                .tamanio()).isEqualTo(100);
    }

    @Test
    void desde_posterior_a_hasta_se_rechaza() {
        var filtros = new FiltrosCompra(null, null, HOY, HOY.minusDays(1));
        assertThatThrownBy(() -> service.listCompras(filtros, OrdenCompra.POR_DEFECTO, 0, 20)).isInstanceOf(DatoInvalidoException.class);
    }

    @Test
    void sin_estado_trae_solo_las_vigentes() {
        long vigente = comprar(BigDecimal.ONE, 1_000_000);
        long anulada = comprar(BigDecimal.ONE, 900_000);
        service.anularCompra(anulada, usuarioId);

        Pagina<CompraResumen> pagina = service.listCompras(FiltrosCompra.ninguno(), OrdenCompra.POR_DEFECTO, 0, 20);

        assertThat(pagina.contenido()).extracting(CompraResumen::id).containsExactly(vigente);
        assertThat(pagina.total()).isEqualTo(1);
        assertThat(pagina.totalPaginas()).isEqualTo(1);
        assertThat(service.listCompras(new FiltrosCompra(null, EstadoCompra.TODAS, null, null), OrdenCompra.POR_DEFECTO, 0, 20).total())
                .isEqualTo(2);
    }

    @Test
    void el_detalle_trae_los_items_con_su_costo_unitario_de_esa_compra() {
        long id = comprar(new BigDecimal("5"), 4_250_000);   // 5 kg for $42.500 -> 850 centavos/g

        CompraDetalle detalle = service.getCompra(id);

        assertThat(detalle.totalCentavos()).isEqualTo(4_250_000);
        assertThat(detalle.cargadaEn()).isNotNull();
        assertThat(detalle.items()).singleElement().satisfies(item -> {
            assertThat(item.insumoNombre()).isEqualTo("Queso");
            assertThat(item.cantidad()).isEqualByComparingTo("5000");
            assertThat(item.costoUnitario()).isEqualByComparingTo("850.000000");
        });
    }

    @Test
    void el_detalle_de_una_compra_inexistente_da_no_encontrado() {
        assertThatThrownBy(() -> service.getCompra(999_999L)).isInstanceOf(NoEncontradoException.class);
    }
}
