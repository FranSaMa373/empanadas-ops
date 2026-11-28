package com.sanmartin.empanadas_backend.finanzas.internal.domain;

import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * What must be sold a week if every empanada were of one product.
 *
 * @param producto        the product that gives this end of the range; null when there are no fixed costs
 * @param margenUnidad    its margin per empanada in centavos; null when there are no fixed costs
 * @param empanadasSemana fixed costs ÷ margin, rounded up to whole empanadas
 * @param docenasSemana   empanadas ÷ 12, one decimal (HALF_UP)
 * @param docenasDia      empanadas ÷ 12 ÷ days open, one decimal (HALF_UP); null when no day opens
 */
public record EscenarioEquilibrio(String producto, Long margenUnidad, @NotNull Long empanadasSemana,
                                  @NotNull BigDecimal docenasSemana, BigDecimal docenasDia) { }
