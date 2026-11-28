package com.sanmartin.empanadas_backend.pedidos.internal.application;

import com.sanmartin.empanadas_backend.pedidos.DiasDeAtencion;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.DiaJornadaVista;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.IntervaloVista;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.JornadaVista;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.DiaJornada;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.IntervaloJornada;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.JornadaSemanal;
import com.sanmartin.empanadas_backend.pedidos.internal.infrastructure.persistence.JornadaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * The week's opening hours (S15): the owner reads and replaces them whole (Configuración >
 * Negocio); the order screen takes today's pickup slots from {@link #semana()}; {@code finanzas}
 * reads the days open through {@link DiasDeAtencion}.
 */
@Service
@RequiredArgsConstructor
public class JornadaService implements DiasDeAtencion {

    private final JornadaRepository jornada;

    @Transactional(readOnly = true)
    public JornadaSemanal semana() {
        return jornada.semana();
    }

    @Transactional(readOnly = true)
    public JornadaVista vista() {
        return vista(jornada.semana());
    }

    /** The 7 days at once; a 400 with the domain's message leaves the stored week as it was. */
    @Transactional
    public JornadaVista reemplazar(List<DiaJornada> dias) {
        JornadaSemanal semana = JornadaSemanal.semana(dias);
        jornada.reemplazar(semana);
        return vista(semana);
    }

    @Override
    @Transactional(readOnly = true)
    public int diasQueAbre() {
        return jornada.semana().diasQueAbre();
    }

    static List<IntervaloVista> intervalos(List<IntervaloJornada> intervalos) {
        return intervalos.stream().map(i -> new IntervaloVista(i.desde(), i.hasta())).toList();
    }

    private static JornadaVista vista(JornadaSemanal semana) {
        List<DiaJornadaVista> dias = semana.dias().stream()
                .map(d -> new DiaJornadaVista(d.dia(), intervalos(d.intervalos())))
                .toList();
        return new JornadaVista(dias, semana.diasQueAbre());
    }
}
