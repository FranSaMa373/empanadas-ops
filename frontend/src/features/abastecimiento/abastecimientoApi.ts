import { apiFetch } from '../../api/client'
import type { components } from '../../api/schema'

// Types come from the backend's OpenAPI: if Java changes, this stops compiling.
export type Insumo = components['schemas']['InsumoResponse']
export type Compra = components['schemas']['CompraResponse']
export type CompraItem = components['schemas']['Item']
export type NuevaCompra = components['schemas']['RegistrarCompraRequest']
export type LineaCompra = components['schemas']['Linea']
export type NuevoInsumo = components['schemas']['CrearInsumoRequest']
export type UnidadBase = Insumo['unidadBase']
export type UnidadCompra = LineaCompra['unidad']

export function listarInsumos(): Promise<Insumo[]> {
  return apiFetch<Insumo[]>('/api/insumos')
}

export function crearInsumo(insumo: NuevoInsumo): Promise<Insumo> {
  return apiFetch<Insumo>('/api/insumos', { method: 'POST', json: insumo })
}

export function listarCompras(): Promise<Compra[]> {
  return apiFetch<Compra[]>('/api/compras')
}

export function registrarCompra(compra: NuevaCompra): Promise<Compra> {
  return apiFetch<Compra>('/api/compras', { method: 'POST', json: compra })
}

export function anularCompra(id: number): Promise<void> {
  return apiFetch<void>(`/api/compras/${id}/anular`, { method: 'POST' })
}

/** Voids the purchase and registers its replacement in one transaction (backend). */
export function corregirCompra(id: number, compra: NuevaCompra): Promise<Compra> {
  return apiFetch<Compra>(`/api/compras/${id}/corregir`, { method: 'POST', json: compra })
}
