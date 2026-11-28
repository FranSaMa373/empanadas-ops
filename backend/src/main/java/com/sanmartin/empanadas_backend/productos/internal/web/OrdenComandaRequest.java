package com.sanmartin.empanadas_backend.productos.internal.web;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/** @param ids every active product exactly once, from the first row of the comanda to the last */
public record OrdenComandaRequest(@NotNull List<@NotNull Long> ids) { }
