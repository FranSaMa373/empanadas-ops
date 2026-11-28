package com.sanmartin.empanadas_backend.pedidos;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * S15: the week's opening hours with intervals per day; the pickup slots of the order screen and
 * the check of a pickup time follow today's intervals. 20/11/2026 is a Friday (VIERNES).
 */
class JornadaApiTest extends PedidosApiSoporte {

    private static final String CONFIGURACION = PEDIDOS + "/configuracion";
    private static final List<String> DIAS =
            List.of("LUNES", "MARTES", "MIERCOLES", "JUEVES", "VIERNES", "SABADO", "DOMINGO");

    /** The whole week: the days given ("12:00-14:00" each), the rest 19:00–23:00. */
    private static String semana(Map<String, List<String>> cambios) {
        List<String> dias = new ArrayList<>();
        for (String dia : DIAS) {
            List<String> intervalos = cambios.getOrDefault(dia, List.of("19:00-23:00"));
            dias.add(dia(dia, intervalos.toArray(String[]::new)));
        }
        return "{\"dias\":[%s]}".formatted(String.join(",", dias));
    }

    private static String dia(String dia, String... intervalos) {
        List<String> json = new ArrayList<>();
        for (String i : intervalos) {
            String[] partes = i.split("-");
            json.add("{\"desde\":\"%s\",\"hasta\":\"%s\"}".formatted(partes[0], partes[1]));
        }
        return "{\"dia\":\"%s\",\"intervalos\":[%s]}".formatted(dia, String.join(",", json));
    }

    private static Map<String, List<String>> cambios(Object... diaEIntervalos) {
        Map<String, List<String>> m = new LinkedHashMap<>();
        for (int i = 0; i < diaEIntervalos.length; i += 2) {
            @SuppressWarnings("unchecked") List<String> intervalos = (List<String>) diaEIntervalos[i + 1];
            m.put((String) diaEIntervalos[i], intervalos);
        }
        return m;
    }

    private void guardarSemana(Object... diaEIntervalos) throws Exception {
        enviar(put(CONFIGURACION), semana(cambios(diaEIntervalos))).andExpect(status().isOk());
    }

    // ---------- the owner edits the week ----------

    @Test
    void por_defecto_abre_los_7_dias_de_19_a_23() throws Exception {
        consultar(CONFIGURACION).andExpect(status().isOk())
                .andExpect(jsonPath("$.dias", hasSize(7)))
                .andExpect(jsonPath("$.dias[*].dia", contains(DIAS.toArray())))
                .andExpect(jsonPath("$.dias[6].intervalos[0].desde").value("19:00"))
                .andExpect(jsonPath("$.dias[6].intervalos[0].hasta").value("23:00"))
                .andExpect(jsonPath("$.diasQueAbre").value(7));
    }

    @Test
    void el_duenio_guarda_martes_de_12_a_14_y_de_19_a_22_y_cierra_el_lunes() throws Exception {
        // out of order in the request: it comes back sorted
        enviar(put(CONFIGURACION), semana(cambios("MARTES", List.of("19:00-22:00", "12:00-14:00"),
                "LUNES", List.of())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dias[1].dia").value("MARTES"))
                .andExpect(jsonPath("$.dias[1].intervalos[*].desde", contains("12:00", "19:00")))
                .andExpect(jsonPath("$.dias[1].intervalos[*].hasta", contains("14:00", "22:00")))
                .andExpect(jsonPath("$.diasQueAbre").value(6));

        consultar(CONFIGURACION).andExpect(status().isOk())
                .andExpect(jsonPath("$.dias[0].dia").value("LUNES"))
                .andExpect(jsonPath("$.dias[0].intervalos", empty()))
                .andExpect(jsonPath("$.dias[1].intervalos[*].desde", contains("12:00", "19:00")))
                .andExpect(jsonPath("$.dias[1].intervalos[*].hasta", contains("14:00", "22:00")))
                .andExpect(jsonPath("$.dias[2].intervalos[0].desde").value("19:00"))
                .andExpect(jsonPath("$.diasQueAbre").value(6));
        assertThat(intervalosGuardados()).isEqualTo(7);
    }

    @Test
    void una_semana_invalida_da_400_en_castellano_y_no_cambia_nada() throws Exception {
        String[][] casos = {
                {semana(cambios("MARTES", List.of("12:00-14:00", "13:00-15:00"))),
                        "Martes: los horarios de 12:00 a 14:00 y de 13:00 a 15:00 se superponen"},
                {semana(cambios("MIERCOLES", List.of("12:07-14:00"))),
                        "Miércoles: los horarios tienen que ser cada 5 minutos (12:07 no lo es)"},
                {semana(cambios("SABADO", List.of("14:00-12:00"))),
                        "Sábado: el horario de 14:00 a 12:00 tiene que empezar antes de terminar"},
                {semana(cambios("DOMINGO", List.of("19:00-19:00"))),
                        "Domingo: el horario de 19:00 a 19:00 tiene que empezar antes de terminar"},
                {"{\"dias\":[%s]}".formatted(String.join(",", DIAS.stream().filter(d -> !d.equals("JUEVES"))
                        .map(d -> dia(d, "19:00-23:00")).toList())),
                        "Falta el jueves: mandá los 7 días de la semana"},
                {"{\"dias\":[%s,%s]}".formatted(String.join(",", DIAS.stream().map(d -> dia(d)).toList()),
                        dia("LUNES")),
                        "El lunes está repetido"},
                {semana(Map.of()).replaceFirst("\"desde\":\"19:00\"", "\"desde\":null"),
                        "Lunes: a un horario le falta el desde o el hasta"},
        };
        for (String[] caso : casos) {
            enviar(put(CONFIGURACION), caso[0])
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(caso[1]));
        }
        consultar(CONFIGURACION).andExpect(jsonPath("$.diasQueAbre").value(7))
                .andExpect(jsonPath("$.dias[1].intervalos[0].desde").value("19:00"));
        assertThat(intervalosGuardados()).isEqualTo(7);
    }

    @Test
    void el_empleado_no_ve_ni_cambia_la_jornada() throws Exception {
        consultar(empleado, CONFIGURACION).andExpect(status().isForbidden());
        enviar(empleado, put(CONFIGURACION), semana(cambios("MARTES", List.of())))
                .andExpect(status().isForbidden());
        consultar(CONFIGURACION).andExpect(jsonPath("$.diasQueAbre").value(7));
    }

    // ---------- pickup slots and checks (today = Friday) ----------

    @Test
    void los_turnos_son_los_de_los_intervalos_de_hoy_despues_de_ahora() throws Exception {
        guardarSemana("VIERNES", List.of("12:00-14:00", "19:00-20:00"), "SABADO", List.of("10:00-11:00"));

        reloj.poner(LocalDateTime.of(2026, 11, 20, 13, 20));
        consultar(empleado, PEDIDOS + "/toma").andExpect(status().isOk())
                .andExpect(jsonPath("$.ahora").value("13:20"))
                .andExpect(jsonPath("$.jornada[*].desde", contains("12:00", "19:00")))
                .andExpect(jsonPath("$.jornada[*].hasta", contains("14:00", "20:00")))
                .andExpect(jsonPath("$.horarios", contains("13:25", "13:30", "13:35", "13:40", "13:45", "13:50",
                        "13:55", "14:00", "19:00", "19:05", "19:10", "19:15", "19:20", "19:25", "19:30", "19:35",
                        "19:40", "19:45", "19:50", "19:55", "20:00")));

        reloj.poner(LocalDateTime.of(2026, 11, 20, 9, 0));
        consultar(empleado, PEDIDOS + "/toma")
                .andExpect(jsonPath("$.horarios", hasSize(38)))
                .andExpect(jsonPath("$.horarios[0]").value("12:00"));

        reloj.poner(LocalDateTime.of(2026, 11, 20, 19, 45));
        consultar(empleado, PEDIDOS + "/toma").andExpect(jsonPath("$.horarios", contains("19:50", "19:55", "20:00")));

        reloj.poner(LocalDateTime.of(2026, 11, 20, 20, 0));
        consultar(empleado, PEDIDOS + "/toma").andExpect(jsonPath("$.horarios", empty()));
    }

    @Test
    void los_extremos_de_la_jornada_pueden_ir_cada_5_minutos_y_los_turnos_tambien() throws Exception {
        guardarSemana("VIERNES", List.of("12:05-12:25"));
        reloj.poner(LocalDateTime.of(2026, 11, 20, 12, 7));

        consultar(CONFIGURACION).andExpect(status().isOk())
                .andExpect(jsonPath("$.dias[4].intervalos[0].desde").value("12:05"))
                .andExpect(jsonPath("$.dias[4].intervalos[0].hasta").value("12:25"));
        consultar(empleado, PEDIDOS + "/toma").andExpect(status().isOk())
                .andExpect(jsonPath("$.horarios", contains("12:10", "12:15", "12:20", "12:25")));
    }

    @Test
    void un_retiro_fuera_de_los_intervalos_de_hoy_da_400_y_mostrador_siempre_vale() throws Exception {
        preciarComun(PRECIO_UNIDAD);
        long carne = crearProducto("Carne");
        guardarSemana("VIERNES", List.of("19:00-22:00", "12:00-14:00"));
        reloj.poner(LocalDateTime.of(2026, 11, 20, 13, 20));

        for (String hora : List.of("16:00", "14:05", "18:55", "22:05")) {
            crearPedido(empleado, hora, null, null, linea(carne, 1, 0))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(
                            "A esa hora no se toman pedidos: hoy se atiende de 12:00 a 14:00 y de 19:00 a 22:00"));
        }
        assertThat(pedidosGuardados()).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM pedido_numero_dia", Long.class)).isZero();

        crearPedido(empleado, "14:00", null, null, linea(carne, 1, 0)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.numero").value(1));
        crearPedido(empleado, "19:00", null, null, linea(carne, 1, 0)).andExpect(status().isCreated());
        crearPedido(empleado, "22:00", null, null, linea(carne, 1, 0)).andExpect(status().isCreated());
        crearPedido(empleado, null, null, null, linea(carne, 1, 0)).andExpect(status().isCreated());
    }

    @Test
    void un_dia_sin_intervalos_no_tiene_turnos_y_solo_toma_mostrador() throws Exception {
        preciarComun(PRECIO_UNIDAD);
        long carne = crearProducto("Carne");
        guardarSemana("VIERNES", List.of());

        consultar(empleado, PEDIDOS + "/toma").andExpect(status().isOk())
                .andExpect(jsonPath("$.jornada", empty()))
                .andExpect(jsonPath("$.horarios", empty()));
        crearPedido(empleado, "20:15", null, null, linea(carne, 1, 0))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("A esa hora no se toman pedidos: hoy no se atiende (solo Mostrador)"));
        assertThat(pedidosGuardados()).isZero();
        crearPedido(empleado, null, null, null, linea(carne, 1, 0)).andExpect(status().isCreated());
    }
}
