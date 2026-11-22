package com.sanmartin.empanadas_backend.pedidos.internal.domain;

import java.time.DayOfWeek;

/** A weekday of the opening hours (S15), Monday first like the week on the wall. Stored as 1–7. */
public enum DiaSemana {
    LUNES("Lunes"), MARTES("Martes"), MIERCOLES("Miércoles"), JUEVES("Jueves"), VIERNES("Viernes"),
    SABADO("Sábado"), DOMINGO("Domingo");

    private final String nombre;

    DiaSemana(String nombre) {
        this.nombre = nombre;
    }

    /** "Miércoles", for the messages. */
    public String nombre() {
        return nombre;
    }

    /** 1 = lunes … 7 = domingo (ISO), the column {@code jornada_intervalo.dia}. */
    public int numero() {
        return ordinal() + 1;
    }

    public static DiaSemana de(DayOfWeek dia) {
        return values()[dia.getValue() - 1];
    }

    public static DiaSemana deNumero(int numero) {
        return values()[numero - 1];
    }
}
