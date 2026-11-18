import { apiFetch } from '../../api/client'
import type { components, paths } from '../../api/schema'

// Types come from the backend's OpenAPI: if Java changes, this stops compiling.
export type Insumo = components['schemas']['InsumoResponse']
export type NuevaCompra = components['schemas']['RegistrarCompraRequest']
export type LineaCompra = components['schemas']['Linea']
export type NuevoInsumo = components['schemas']['CrearInsumoRequest']
/** PUT /api/insumos/{id}: `unidadBase` optional (kept when absent), `version` as read from the list. */
export type CambiosInsumo = components['schemas']['ActualizarInsumoRequest']
export type EstadoInsumos = NonNullable<NonNullable<paths['/api/insumos']['get']['parameters']['query']>['estado']>
export type UnidadBase = Insumo['unidadBase']
export type UnidadCompra = LineaCompra['unidad']

/** One row of the purchases list: no items, just their count. */
export type CompraResumen = components['schemas']['CompraResumen']
export type CompraItem = components['schemas']['Item']
/** One purchase with its items (GET /api/compras/{id}). */
export type CompraDetalle = components['schemas']['CompraDetalle']
export type Pagina<T> = Omit<components['schemas']['PaginaCompraResumen'], 'contenido'> & { contenido: T[] }
export type EstadoCompras = NonNullable<NonNullable<paths['/api/compras']['get']['parameters']['query']>['estado']>

/** Server-side filters of the purchases list; empty values are not sent. */
export type FiltrosCompras = {
  texto?: string
  estado?: EstadoCompras
  desde?: string
  hasta?: string
  /** "fecha,desc": see CompraController for the fields. */
  orden?: string
}

export const TAMANIO_PAGINA = 20

/** Active supplies by default (what the purchase form offers); inactive ones only when asked for. */
export function listarInsumos(estado: EstadoInsumos = 'ACTIVOS'): Promise<Insumo[]> {
  return apiFetch<Insumo[]>(`/api/insumos?estado=${estado}`)
}

export function actualizarInsumo(id: number, cambios: CambiosInsumo): Promise<Insumo> {
  return apiFetch<Insumo>(`/api/insumos/${id}`, { method: 'PUT', json: cambios })
}

/** Soft delete: the supply keeps its history but is no longer offered in purchases. */
export function desactivarInsumo(id: number): Promise<void> {
  return apiFetch<void>(`/api/insumos/${id}/desactivar`, { method: 'POST', idempotente: true })
}

export function reactivarInsumo(id: number): Promise<void> {
  return apiFetch<void>(`/api/insumos/${id}/reactivar`, { method: 'POST', idempotente: true })
}

export function crearInsumo(insumo: NuevoInsumo): Promise<Insumo> {
  return apiFetch<Insumo>('/api/insumos', { method: 'POST', idempotente: true, json: insumo })
}

/** One page of purchases matching the filters; `pagina` starts at 0. */
export function listarCompras(
  filtros: FiltrosCompras,
  pagina: number,
  tamanio = TAMANIO_PAGINA,
): Promise<Pagina<CompraResumen>> {
  const params = new URLSearchParams()
  for (const [clave, valor] of Object.entries(filtros)) {
    if (valor) params.set(clave, valor)
  }
  params.set('pagina', String(pagina))
  params.set('tamanio', String(tamanio))
  return apiFetch<Pagina<CompraResumen>>(`/api/compras?${params}`)
}

export function getCompra(id: number): Promise<CompraDetalle> {
  return apiFetch<CompraDetalle>(`/api/compras/${id}`)
}

export function registrarCompra(compra: NuevaCompra): Promise<CompraDetalle> {
  return apiFetch<CompraDetalle>('/api/compras', { method: 'POST', idempotente: true, json: compra })
}

export function anularCompra(id: number): Promise<void> {
  return apiFetch<void>(`/api/compras/${id}/anular`, { method: 'POST', idempotente: true })
}

/** Voids the purchase and registers its replacement in one transaction (backend). */
export function corregirCompra(id: number, compra: NuevaCompra): Promise<CompraDetalle> {
  return apiFetch<CompraDetalle>(`/api/compras/${id}/corregir`, { method: 'POST', idempotente: true, json: compra })
}
