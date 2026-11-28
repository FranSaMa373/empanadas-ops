import { apiFetch } from '../../api/client'
import type { components, paths } from '../../api/schema'

// Types come from the backend's OpenAPI: if Java changes, this stops compiling.
/** One row of the products list: no recipe, just the ingredient count and the cost summary. */
export type ProductoResumen = components['schemas']['ProductoResumen']
/** A product with its recipe and costs (GET /api/productos/{id}). */
export type ProductoDetalle = components['schemas']['ProductoDetalle']
export type Receta = components['schemas']['Receta']
export type Ingrediente = components['schemas']['Ingrediente']
export type EstadoCosto = ProductoResumen['estadoCosto']
export type EstadoProductos = NonNullable<NonNullable<paths['/api/productos']['get']['parameters']['query']>['estado']>
export type PaginaProductos = components['schemas']['PaginaProductoResumen']
export type RenombrarProducto = components['schemas']['RenombrarProductoRequest']
export type NuevoProducto = components['schemas']['CrearProductoRequest']
/** One row of the printed comanda: `nombreCorto` is already the name when the product has no short one. */
export type ProductoDeComanda = components['schemas']['ProductoDeComanda']

/**
 * PUT /api/productos/{id}/receta. Written by hand on purpose: the backend has two records
 * named `Ingrediente` (the request's and the detail's), so the generated `DefinirReceta`
 * wrongly types its ingredients as the detail's. The request only takes supply and quantity.
 */
export type IngredienteNuevo = { insumoId: number; cantidad: number }
export type DefinirReceta = { rinde: number; version: number; ingredientes: IngredienteNuevo[] }

/** Server-side filters of the products list; empty values are not sent. */
export type FiltrosProductos = {
  texto?: string
  estado?: EstadoProductos
  /** "nombre,asc" or "nombre,desc": the cost is computed on read, so it does not sort. */
  orden?: string
}

export const TAMANIO_PAGINA = 20

/** One page of products matching the filters; `pagina` starts at 0. */
export function listarProductos(
  filtros: FiltrosProductos,
  pagina: number,
  tamanio = TAMANIO_PAGINA,
): Promise<PaginaProductos> {
  const params = new URLSearchParams()
  for (const [clave, valor] of Object.entries(filtros)) {
    if (valor) params.set(clave, valor)
  }
  params.set('pagina', String(pagina))
  params.set('tamanio', String(tamanio))
  return apiFetch<PaginaProductos>(`/api/productos?${params}`)
}

export function getProducto(id: number): Promise<ProductoDetalle> {
  return apiFetch<ProductoDetalle>(`/api/productos/${id}`)
}

export function crearProducto(producto: NuevoProducto): Promise<ProductoDetalle> {
  return apiFetch<ProductoDetalle>('/api/productos', { method: 'POST', idempotente: true, json: producto })
}

export function renombrarProducto(id: number, cambios: RenombrarProducto): Promise<ProductoDetalle> {
  return apiFetch<ProductoDetalle>(`/api/productos/${id}`, { method: 'PUT', json: cambios })
}

/** The active products in the comanda's order. */
export function getOrdenComanda(): Promise<ProductoDeComanda[]> {
  return apiFetch<ProductoDeComanda[]>('/api/productos/orden-comanda')
}

/** Saves the whole order: every active product id exactly once, first to last (PUT, idempotent by nature). */
export function ordenarComanda(ids: number[]): Promise<void> {
  return apiFetch<void>('/api/productos/orden-comanda', { method: 'PUT', json: { ids } })
}

/** Soft delete: the product keeps its recipe and can be reactivated. */
export function desactivarProducto(id: number): Promise<void> {
  return apiFetch<void>(`/api/productos/${id}/desactivar`, { method: 'POST', idempotente: true })
}

export function reactivarProducto(id: number): Promise<void> {
  return apiFetch<void>(`/api/productos/${id}/reactivar`, { method: 'POST', idempotente: true })
}

/** Creates or replaces the whole recipe. */
export function definirReceta(id: number, receta: DefinirReceta): Promise<ProductoDetalle> {
  return apiFetch<ProductoDetalle>(`/api/productos/${id}/receta`, { method: 'PUT', json: receta })
}

export function quitarReceta(id: number, version: number): Promise<ProductoDetalle> {
  return apiFetch<ProductoDetalle>(`/api/productos/${id}/receta?version=${version}`, { method: 'DELETE' })
}
