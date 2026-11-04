package com.sanmartin.empanadas_backend.abastecimiento.internal.application.command;

import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.OrigenCompra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.UnidadCompra;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Command shared by every entry channel (REST today, the owner's chatbot later).
 * Field rules live here so all channels get them; rules that need data
 * (supply exists, is active, unit compatibility) live in the use case and domain.
 */
public record RegistrarCompra(
        @NotNull(message = "La fecha es obligatoria")
        @PastOrPresent(message = "La fecha de la compra no puede ser futura")
        LocalDate fecha,

        String proveedor,

        @NotNull OrigenCompra origen,

        @NotNull Long registradaPor,

        @NotEmpty(message = "La compra debe tener al menos un ítem")
        List<@Valid @NotNull Linea> lineas) {

    public record Linea(
            @NotNull(message = "Falta el insumo")
            Long insumoId,

            // Same shape as the column numeric(18,4): 14 integer digits, 4 decimals.
            @NotNull(message = "Falta la cantidad")
            @Positive(message = "La cantidad debe ser mayor a cero")
            @Digits(integer = 14, fraction = 4, message = "La cantidad admite hasta 14 enteros y 4 decimales")
            BigDecimal cantidad,

            @NotNull(message = "Falta la unidad")
            UnidadCompra unidad,

            @NotNull(message = "Falta el costo")
            @Positive(message = "El costo debe ser mayor a cero")
            Long costoCentavos) { }
}
