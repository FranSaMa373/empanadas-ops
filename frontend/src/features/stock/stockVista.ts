import type { UnidadBase } from '../abastecimiento/abastecimientoApi'
import { formatCantidad } from '../abastecimiento/unidades'
import type { Movimiento, OrigenMovimiento, TipoMovimiento } from './stockApi'

/**
 * A stock quantity as the owner reads it: supplies in kg / l / u like the purchase ticket
 * ("1,5 kg", "250 g"), empanadas always in units ("60 u"). `unidad` null = a product.
 */
export function formatStock(cantidad: number, unidad: UnidadBase | null | undefined): string {
  return formatCantidad(cantidad, unidad ?? 'UNIDAD')
}

/** "+2 kg", "−250 g", "0 g": the sign is part of a movement (U+2212, the typographic minus). */
export function formatStockConSigno(cantidad: number, unidad: UnidadBase | null | undefined): string {
  const signo = cantidad > 0 ? '+' : cantidad < 0 ? '−' : ''
  return `${signo}${formatStock(Math.abs(cantidad), unidad)}`
}

export const etiquetaTipoMovimiento: Record<TipoMovimiento, string> = {
  INGRESO: 'Ingreso',
  EGRESO: 'Egreso',
  AJUSTE: 'Ajuste',
}

/** Plural, for the "Tipo" filter. */
export const filtroTipoMovimiento: Record<TipoMovimiento, string> = {
  INGRESO: 'Ingresos',
  EGRESO: 'Egresos',
  AJUSTE: 'Ajustes',
}

export function esTipoMovimiento(valor: string): valor is TipoMovimiento {
  return valor === 'INGRESO' || valor === 'EGRESO' || valor === 'AJUSTE'
}

const textoOrigen: Record<OrigenMovimiento, string> = {
  COMPRA: 'Compra',
  ANULACION_COMPRA: 'Anulación de',
  CORRECCION_COMPRA: 'Corrección de',
  EGRESO_MANUAL: 'Egreso manual',
  AJUSTE: 'Ajuste',
  PRODUCCION: 'Producción',
  INGRESO_MANUAL: 'Ingreso manual (sin descontar insumos)',
  CONSUMO_PRODUCCION: 'Consumo de producción',
}

/**
 * Where a movement came from. Purchase movements name the purchase ("Compra CO-12",
 * "Anulación de CO-12") and link to its detail; the reason (an egress's motivo, or
 * "60 × Carne" for supplies an empanada ingress used) goes on its own line.
 */
export function origenDe(movimiento: Movimiento): { texto: string; compra: { id: number; codigo: string } | null } {
  const base = textoOrigen[movimiento.origen]
  if (movimiento.compraId != null && movimiento.compraCodigo) {
    return { texto: base, compra: { id: movimiento.compraId, codigo: movimiento.compraCodigo } }
  }
  return { texto: base, compra: null }
}

/**
 * When the zero floor cut a purchase's undo, the movement keeps what was asked:
 * "se pidió −5 kg; el resto ya se había consumido". Null when nothing was cut.
 */
export function trazaSolicitada(movimiento: Movimiento): string | null {
  if (movimiento.solicitada == null) return null
  return `se pidió ${formatStockConSigno(movimiento.solicitada, movimiento.unidadBase)}; el resto ya se había consumido`
}

const cantidadEditable = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 4, useGrouping: false })

/** 2.5 -> "2,5": the balance as the person would type it back in the stock field. */
export function stockParaEditar(cantidad: number): string {
  return cantidadEditable.format(cantidad)
}

/**
 * "1,5" or "1.5" -> 1.5, at most 4 decimals like the column numeric(18,4); `entera` for empanadas.
 * `cero` accepts 0 (a count can be zero; an egress or ingress cannot). Null when invalid.
 */
export function parseStock(texto: string, { entera = false, cero = false } = {}): number | null {
  const normalizado = texto.trim().replace(',', '.')
  const patron = entera ? /^\d+$/ : /^\d+(\.\d{1,4})?$/
  if (!patron.test(normalizado)) return null
  const valor = Number(normalizado)
  return valor > 0 || (cero && valor === 0) ? valor : null
}
