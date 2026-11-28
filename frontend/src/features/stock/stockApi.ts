import { apiFetch } from '../../api/client'
import type { components, paths } from '../../api/schema'

// Types come from the backend's OpenAPI: if Java changes, this stops compiling.
/** The balance of one item: supplies in their base unit (g, ml, u), empanadas in units. */
export type SaldoItem = components['schemas']['SaldoItem']
/** One row of the movements ledger, with item and user names already resolved. */
export type Movimiento = components['schemas']['MovimientoVista']
export type PaginaMovimientos = components['schemas']['PaginaMovimientoVista']
export type TipoItem = Movimiento['tipoItem']
export type TipoMovimiento = Movimiento['tipo']
/**
 * The order origins (PEDIDO, PRODUCCION_PEDIDO, CANCELACION_PEDIDO, AGREGADO_PEDIDO) are added by
 * hand until schema.d.ts is regenerated with the pedidos module; afterwards the union just repeats them.
 */
export type OrigenMovimiento =
  | Movimiento['origen']
  | 'PEDIDO'
  | 'PRODUCCION_PEDIDO'
  | 'CANCELACION_PEDIDO'
  | 'AGREGADO_PEDIDO'
/** "Gasté X": a positive quantity and an optional reason. */
export type Egreso = components['schemas']['EgresoRequest']
/** Editing the stock number: what was counted and the balance seen when the edit started. */
export type Ajuste = components['schemas']['AjusteRequest']
/** Empanadas in, with the "Usar insumos actuales" checkbox. */
export type IngresoProducto = components['schemas']['IngresoProductoRequest']
/** What the user chose to do in "Nuevo movimiento"; an AJUSTE is stored as an INGRESO or an EGRESO. */
export type Operacion = components['schemas']['LineaInsumoRequest']['operacion']
/** One supply of a "Nuevo movimiento"; for AJUSTE `cantidad` is the stock counted and `visto` the one shown. */
export type LineaInsumo = components['schemas']['LineaInsumoRequest']
/** One empanada of a "Nuevo movimiento", with the checkbox for an INGRESO. */
export type LineaProducto = components['schemas']['LineaProductoRequest']

type ConsultaMovimientos = NonNullable<paths['/api/stock/movimientos']['get']['parameters']['query']>

/** Server-side filters and order of the movements list; absent values are not sent. */
export type FiltrosMovimientos = Pick<ConsultaMovimientos, 'itemId' | 'movimiento'> & {
  origen?: OrigenMovimiento
  /** "cantidad,desc": see StockController for the fields. */
  orden?: string
}

export const TAMANIO_PAGINA = 20

/**
 * With `ids`, exactly one element per id (0 for an item that never moved). Without them, every
 * item of that type that has a balance: an item absent from that answer has 0.
 */
export function listarSaldos(tipo: TipoItem, ids?: readonly number[]): Promise<SaldoItem[]> {
  const params = new URLSearchParams({ tipo })
  if (ids) params.set('ids', ids.join(','))
  return apiFetch<SaldoItem[]>(`/api/stock/saldos?${params}`)
}

/** One page of movements (newest first unless `orden` says otherwise); `pagina` starts at 0. */
export function listarMovimientos(
  tipo: TipoItem,
  filtros: FiltrosMovimientos,
  pagina: number,
  tamanio = TAMANIO_PAGINA,
): Promise<PaginaMovimientos> {
  const params = new URLSearchParams({ tipo })
  if (filtros.itemId != null) params.set('itemId', String(filtros.itemId))
  if (filtros.movimiento) params.set('movimiento', filtros.movimiento)
  if (filtros.origen) params.set('origen', filtros.origen)
  if (filtros.orden) params.set('orden', filtros.orden)
  params.set('pagina', String(pagina))
  params.set('tamanio', String(tamanio))
  return apiFetch<PaginaMovimientos>(`/api/stock/movimientos?${params}`)
}

/** Several supplies in one transaction: every line is saved, or none. Answers each line's balance. */
export function registrarMovimientosInsumos(lineas: LineaInsumo[]): Promise<SaldoItem[]> {
  return apiFetch<SaldoItem[]>('/api/stock/insumos/movimientos', { method: 'POST', idempotente: true, json: { lineas } })
}

/** Several empanadas in one transaction, like registrarMovimientosInsumos. */
export function registrarMovimientosProductos(lineas: LineaProducto[]): Promise<SaldoItem[]> {
  return apiFetch<SaldoItem[]>('/api/stock/productos/movimientos', { method: 'POST', idempotente: true, json: { lineas } })
}

export function egresarInsumo(id: number, egreso: Egreso): Promise<SaldoItem> {
  return apiFetch<SaldoItem>(`/api/stock/insumos/${id}/egresos`, { method: 'POST', idempotente: true, json: egreso })
}

export function ajustarInsumo(id: number, ajuste: Ajuste): Promise<SaldoItem> {
  return apiFetch<SaldoItem>(`/api/stock/insumos/${id}`, { method: 'PUT', idempotente: true, json: ajuste })
}

export function ingresarProducto(id: number, ingreso: IngresoProducto): Promise<SaldoItem> {
  return apiFetch<SaldoItem>(`/api/stock/productos/${id}/ingresos`, { method: 'POST', idempotente: true, json: ingreso })
}

export function egresarProducto(id: number, egreso: Egreso): Promise<SaldoItem> {
  return apiFetch<SaldoItem>(`/api/stock/productos/${id}/egresos`, { method: 'POST', idempotente: true, json: egreso })
}

export function ajustarProducto(id: number, ajuste: Ajuste): Promise<SaldoItem> {
  return apiFetch<SaldoItem>(`/api/stock/productos/${id}`, { method: 'PUT', idempotente: true, json: ajuste })
}
