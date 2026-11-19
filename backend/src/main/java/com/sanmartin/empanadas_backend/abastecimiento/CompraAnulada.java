package com.sanmartin.empanadas_backend.abastecimiento;

import java.util.List;

/**
 * A purchase was voided on purpose (not replaced by a correction, see {@link CompraCorregida}).
 * Published inside the void's transaction.
 *
 * @param usuarioId who voided it
 * @param lineas    the voided purchase's lines, in each supply's base unit
 */
public record CompraAnulada(Long compraId, String codigo, Long usuarioId, List<CantidadInsumo> lineas) { }
