package com.sanmartin.empanadas_backend.abastecimiento.internal.web;

import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.UnidadBase;
import jakarta.validation.constraints.NotNull;

/**
 * Shape checks only; the rules (not blank, unique, unit only without purchases) live in the
 * service and the entity.
 *
 * @param unidadBase optional: null keeps the current unit
 * @param version    the version the client read (InsumoResponse.version); a stale one is a 409
 */
public record ActualizarInsumoRequest(@NotNull String nombre, UnidadBase unidadBase, @NotNull Long version) { }
