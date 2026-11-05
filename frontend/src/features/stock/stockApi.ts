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
export type OrigenMovimiento = Movimiento['origen']
/** "Gasté X": a positive quantity and an optional reason. */
export type Egreso = components['schemas']['EgresoRequest']
/** Editing the stock number: what was counted and the balance seen when the edit started. */
export type Ajuste = components['schemas']['AjusteRequest']
/** Empanadas in, with the "Usar insumos actuales" checkbox. */
export type IngresoProducto = components['schemas']['IngresoProductoRequest']

type ConsultaMovimientos = NonNullable<paths['/api/stock/movimientos']['get']['parameters']['query']>

/** Server-side filters of the movements list; absent values are not sent. */
export type FiltrosMovimientos = Pick<ConsultaMovimientos, 'itemId' | 'movimiento'>

export const TAMANIO_PAGINA = 20

/** Without `ids`, every item of that type with a balance. An item absent from the answer has 0. */
export function listarSaldos(tipo: TipoItem, ids?: readonly number[]): Promise<SaldoItem[]> {
  const params = new URLSearchParams({ tipo })
  if (ids) params.set('ids', ids.join(','))
  return apiFetch<SaldoItem[]>(`/api/stock/saldos?${params}`)
}

/** One page of movements, newest first; `pagina` starts at 0. */
export function listarMovimientos(
  tipo: TipoItem,
  filtros: FiltrosMovimientos,
  pagina: number,
  tamanio = TAMANIO_PAGINA,
): Promise<PaginaMovimientos> {
  const params = new URLSearchParams({ tipo })
  if (filtros.itemId != null) params.set('itemId', String(filtros.itemId))
  if (filtros.movimiento) params.set('movimiento', filtros.movimiento)
  params.set('pagina', String(pagina))
  params.set('tamanio', String(tamanio))
  return apiFetch<PaginaMovimientos>(`/api/stock/movimientos?${params}`)
}

export function egresarInsumo(id: number, egreso: Egreso): Promise<SaldoItem> {
  return apiFetch<SaldoItem>(`/api/stock/insumos/${id}/egresos`, { method: 'POST', json: egreso })
}

export function ajustarInsumo(id: number, ajuste: Ajuste): Promise<SaldoItem> {
  return apiFetch<SaldoItem>(`/api/stock/insumos/${id}`, { method: 'PUT', json: ajuste })
}

export function ingresarProducto(id: number, ingreso: IngresoProducto): Promise<SaldoItem> {
  return apiFetch<SaldoItem>(`/api/stock/productos/${id}/ingresos`, { method: 'POST', json: ingreso })
}

export function egresarProducto(id: number, egreso: Egreso): Promise<SaldoItem> {
  return apiFetch<SaldoItem>(`/api/stock/productos/${id}/egresos`, { method: 'POST', json: egreso })
}

export function ajustarProducto(id: number, ajuste: Ajuste): Promise<SaldoItem> {
  return apiFetch<SaldoItem>(`/api/stock/productos/${id}`, { method: 'PUT', json: ajuste })
}
