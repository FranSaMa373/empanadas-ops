package com.sanmartin.empanadas_backend.pedidos.internal.application.query;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.CanalPedido;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.EstadoPago;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.EstadoPedido;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.MedioPago;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * An order as the screens and the comanda show it. Amounts in centavos, frozen when it was taken.
 *
 * @param numero            the number of the day (S9), printed as "N° 41"
 * @param fecha             business day it was taken
 * @param retiraA           pickup time "HH:mm"; null = Mostrador
 * @param mostrador         retiraA is null
 * @param horaPedido        "HH:mm" it was taken (what a Mostrador order is sorted by)
 * @param ahorro            totalPorUnidad − total ("ahorra $ X")
 * @param horno             empanadas to the oven, all products
 * @param fritas            fried empanadas, all products
 * @param avisosStock       what the stock warned when the order was taken (S3); empty when nothing
 */
public record PedidoVista(@NotNull Long id,
                          @NotNull Integer numero,
                          @NotNull LocalDate fecha,
                          @NotNull CanalPedido canal,
                          @JsonFormat(pattern = "HH:mm") @Schema(type = "string", example = "20:30") LocalTime retiraA,
                          @NotNull Boolean mostrador,
                          @NotNull @JsonFormat(pattern = "HH:mm") @Schema(type = "string", example = "20:02")
                          LocalTime horaPedido,
                          String nombre,
                          String telefono,
                          @NotNull EstadoPedido estado,
                          @NotNull EstadoPago pago,
                          MedioPago medioPago,
                          @NotNull Boolean usarCombos,
                          @NotNull Long total,
                          @NotNull Long totalPorUnidad,
                          @NotNull Long ahorro,
                          @NotNull List<PedidoComboVista> combos,
                          @NotNull List<PedidoLineaVista> lineas,
                          @NotNull Integer cantidadEmpanadas,
                          @NotNull Integer horno,
                          @NotNull Integer fritas,
                          @NotNull List<String> avisosStock,
                          Instant impresoEn,
                          Instant cobradoEn,
                          Instant retiradoEn,
                          Instant canceladoEn,
                          @NotNull Instant creadoEn) { }
