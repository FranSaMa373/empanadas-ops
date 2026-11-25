package com.sanmartin.empanadas_backend.catalogo.internal.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.time.DayOfWeek;

/** A weekday as the column {@code combo_dia.dia}: 1 = lunes … 7 = domingo (ISO). */
@Converter
public class DiaSemanaConverter implements AttributeConverter<DayOfWeek, Short> {

    @Override
    public Short convertToDatabaseColumn(DayOfWeek dia) {
        return dia == null ? null : (short) dia.getValue();
    }

    @Override
    public DayOfWeek convertToEntityAttribute(Short numero) {
        return numero == null ? null : DayOfWeek.of(numero);
    }
}
