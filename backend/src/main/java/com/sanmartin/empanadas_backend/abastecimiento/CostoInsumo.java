package com.sanmartin.empanadas_backend.abastecimiento;

import java.math.BigDecimal;

/**
 * Current cost of one supply, as other modules see it.
 *
 * @param costoUnitario cost of one base unit in centavos (scale 6); {@code null} when the supply was never bought
 */
public record CostoInsumo(
        Long id,
        String nombre,
        UnidadBase unidadBase,
        BigDecimal costoUnitario,
        boolean activo) { }
