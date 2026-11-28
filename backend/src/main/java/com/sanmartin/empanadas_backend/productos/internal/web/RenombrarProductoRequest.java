package com.sanmartin.empanadas_backend.productos.internal.web;

import jakarta.validation.constraints.NotNull;

/**
 * Replaces both names (PUT): an absent or blank nombreCorto removes it, so the comanda prints the name.
 *
 * @param nombreCorto abbreviation printed in the comanda, up to 12 letters
 * @param version     the version the client read (ProductoDetalle.version); a stale one is a 409
 */
public record RenombrarProductoRequest(@NotNull String nombre, String nombreCorto, @NotNull Long version) { }
