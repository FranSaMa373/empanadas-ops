import type { UnidadBase } from '../abastecimiento/abastecimientoApi'
import { formatCantidad, formatCostoUnitario } from '../abastecimiento/unidades'
import type { Movimiento, Operacion, OrigenMovimiento, TipoItem, TipoMovimiento } from './stockApi'

/**
 * A stock quantity as the owner reads it: supplies in kg / l / u like the purchase ticket
 * ("1,5 kg", "250 g"), empanadas always in units ("60 u"). `unidad` null = a product.
 */
export function formatStock(cantidad: number, unidad: UnidadBase | null | undefined): string {
  return formatCantidad(cantidad, unidad ?? 'UNIDAD')
}

/**
 * A movement's quantity, always without sign: the type pill already says whether the stock went
 * up (Ingreso) or down (Egreso), so "Egreso −200 g" would read as a double negative.
 */
export function formatCantidadMovimiento(cantidad: number, unidad: UnidadBase | null | undefined): string {
  return formatStock(Math.abs(cantidad), unidad)
}

/** What happened to the stock. Why it happened (a purchase, an adjustment…) is the origin. */
export const etiquetaTipoMovimiento: Record<TipoMovimiento, string> = {
  INGRESO: 'Ingreso',
  EGRESO: 'Egreso',
}

/** Plural, for the "Tipo" filter. */
export const filtroTipoMovimiento: Record<TipoMovimiento, string> = {
  INGRESO: 'Ingresos',
  EGRESO: 'Egresos',
}

export function esTipoMovimiento(valor: string): valor is TipoMovimiento {
  return valor === 'INGRESO' || valor === 'EGRESO'
}

/** The choice at the top of "Nuevo movimiento": an Ajuste is saved as an Ingreso or an Egreso. */
export const etiquetaOperacion: Record<Operacion, string> = {
  INGRESO: 'Ingreso',
  EGRESO: 'Egreso',
  AJUSTE: 'Ajuste',
}

/**
 * Short on purpose: the type already says the direction, so a manual ingress and a manual egress
 * are both "Manual", and the supplies an empanada batch used say "Producción" (the batch on the
 * second line).
 */
const textoOrigen: Record<OrigenMovimiento, string> = {
  COMPRA: 'Compra',
  ANULACION_COMPRA: 'Anulación de',
  CORRECCION_COMPRA: 'Corrección de',
  EGRESO_MANUAL: 'Manual',
  AJUSTE: 'Ajuste',
  PRODUCCION: 'Producción',
  INGRESO_MANUAL: 'Manual',
  CONSUMO_PRODUCCION: 'Producción',
  PEDIDO: 'Pedido',
  PRODUCCION_PEDIDO: 'Producción por pedido',
  CANCELACION_PEDIDO: 'Cancelación de pedido',
  AGREGADO_PEDIDO: 'Agregado por pedido',
}

/**
 * The "Origen" filter of each tab: only the origins that tab can have. The two manual origins say
 * their direction here, because the filter lists them side by side.
 */
export const filtroOrigen: Record<TipoItem, Partial<Record<OrigenMovimiento, string>>> = {
  INSUMO: {
    COMPRA: 'Compras',
    ANULACION_COMPRA: 'Anulaciones de compra',
    CORRECCION_COMPRA: 'Correcciones de compra',
    CONSUMO_PRODUCCION: 'Producción',
    AGREGADO_PEDIDO: 'Agregados por pedido',
    AJUSTE: 'Ajustes',
    INGRESO_MANUAL: 'Manuales (ingresos)',
    EGRESO_MANUAL: 'Manuales (egresos)',
  },
  PRODUCTO: {
    PEDIDO: 'Pedidos',
    PRODUCCION_PEDIDO: 'Producción por pedido',
    CANCELACION_PEDIDO: 'Cancelaciones de pedido',
    PRODUCCION: 'Producción',
    AJUSTE: 'Ajustes',
    INGRESO_MANUAL: 'Manuales (ingresos)',
    EGRESO_MANUAL: 'Manuales (egresos)',
  },
}

export function esOrigenDe(tipo: TipoItem, valor: string): valor is OrigenMovimiento {
  return Object.hasOwn(filtroOrigen[tipo], valor)
}

/**
 * Where a movement came from. Purchase movements name the purchase ("Compra CO-12",
 * "Anulación de CO-12") and link to its detail; the reason (a manual movement's motivo, or
 * "60 × Carne" for the supplies an empanada batch used) goes on its own line.
 */
export function origenDe(movimiento: Movimiento): { texto: string; compra: { id: number; codigo: string } | null } {
  const base = textoOrigen[movimiento.origen]
  if (movimiento.compraId != null && movimiento.compraCodigo) {
    return { texto: base, compra: { id: movimiento.compraId, codigo: movimiento.compraCodigo } }
  }
  return { texto: base, compra: null }
}

/**
 * The second line under a movement's quantity, or null:
 * - a supply an order's production lacked, added automatically: "al último precio, $ 5.000 / kg",
 *   or "sin precio: nunca se compró";
 * - when the zero floor cut a movement, what was asked (without sign, like the quantity):
 *   a purchase's undo "se pidió 5 kg; el resto ya se había consumido"; the supplies of an order's
 *   production before supplies were added automatically, "se necesitaban 300 g; no había más".
 */
export function trazaSolicitada(movimiento: Movimiento): string | null {
  if (movimiento.origen === 'AGREGADO_PEDIDO') {
    if (movimiento.costoUnitario == null) return 'sin precio: nunca se compró'
    return `al último precio, ${formatCostoUnitario(movimiento.costoUnitario, movimiento.unidadBase ?? 'UNIDAD').principal}`
  }
  if (movimiento.solicitada == null) return null
  const pedida = formatCantidadMovimiento(movimiento.solicitada, movimiento.unidadBase)
  if (movimiento.origen === 'CONSUMO_PRODUCCION') return `se necesitaban ${pedida}; no había más`
  return `se pidió ${pedida}; el resto ya se había consumido`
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
