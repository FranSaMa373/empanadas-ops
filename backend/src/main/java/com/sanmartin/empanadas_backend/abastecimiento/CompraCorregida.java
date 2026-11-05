package com.sanmartin.empanadas_backend.abastecimiento;

import java.util.List;

/**
 * A purchase was edited: the original was voided and replaced, keeping its code. Not published
 * when the edit changed nothing. Published inside the correction's transaction.
 *
 * @param compraId   the replacement
 * @param usuarioId  who corrected it
 * @param anteriores the original's lines, in each supply's base unit
 * @param nuevas     the replacement's lines, in each supply's base unit
 */
public record CompraCorregida(Long compraId, String codigo, Long usuarioId,
                              List<CantidadInsumo> anteriores, List<CantidadInsumo> nuevas) { }
