import { apiFetch } from '../../api/client'
import type { components } from '../../api/schema'

// Types come from the backend's OpenAPI: if Java changes, this stops compiling. Prices in centavos.
/** A tarifa: only the unit has a price; the dozen (× 12) and half dozen (× 6) come computed. */
export type TarifaVista = components['schemas']['TarifaVista']
export type TarifaDeProducto = components['schemas']['TarifaDeProducto']
export type ComboVista = components['schemas']['ComboVista']
export type MargenesCatalogo = components['schemas']['MargenesCatalogo']
export type MargenProducto = components['schemas']['MargenProducto']
export type MargenCombo = components['schemas']['MargenCombo']
export type Cotizar = components['schemas']['Cotizar']
/** A combo charged in a quote: the chosen one, or one applied automatically `veces` times. */
// mirrors ComboAplicado.java; replace with generated type at integration
export type ComboAplicado = { comboId: number; nombre: string; cantidad: number; precio: number; veces: number }
/**
 * `combos` and `limiteSuperado` (Cotizacion.java) are added by hand until schema.d.ts is
 * regenerated; both optional, like the record's nullable fields.
 */
export type Cotizacion = components['schemas']['Cotizacion'] & {
  combos?: ComboAplicado[] | null
  limiteSuperado?: boolean | null
}
export type GuardarTarifa = components['schemas']['TarifaRequest']
/** `dias`: the weekdays it applies on; empty = every day. */
export type GuardarCombo = {
  nombre: string
  cantidad: number
  precio: number
  tarifaIds: number[]
  dias: ComboVista['dias']
}

/** The seeded default; it always exists (V14). */
export function tarifaComun(tarifas: readonly TarifaVista[]): TarifaVista | undefined {
  return tarifas.find((t) => t.comun)
}

const BASE = '/api/catalogo'

export function listarTarifas(): Promise<TarifaVista[]> {
  return apiFetch<TarifaVista[]>(`${BASE}/tarifas`)
}

export function crearTarifa(tarifa: GuardarTarifa): Promise<TarifaVista> {
  return apiFetch<TarifaVista>(`${BASE}/tarifas`, { method: 'POST', idempotente: true, json: tarifa })
}

export function actualizarTarifa(id: number, tarifa: GuardarTarifa & { version: number }): Promise<TarifaVista> {
  return apiFetch<TarifaVista>(`${BASE}/tarifas/${id}`, { method: 'PUT', json: tarifa })
}

/** 409 for Común and for a tarifa a product or an active combo uses (the detail says which). */
export function desactivarTarifa(id: number): Promise<void> {
  return apiFetch<void>(`${BASE}/tarifas/${id}/desactivar`, { method: 'POST', idempotente: true })
}

export function reactivarTarifa(id: number): Promise<void> {
  return apiFetch<void>(`${BASE}/tarifas/${id}/reactivar`, { method: 'POST', idempotente: true })
}

/** The product's tarifa: Común unless another one was assigned. */
export function getTarifaDeProducto(productoId: number): Promise<TarifaDeProducto> {
  return apiFetch<TarifaDeProducto>(`${BASE}/productos/${productoId}/tarifa`)
}

/** Replaces the product's tarifa; choosing Común goes back to the default. Repeating it changes nothing. */
export function asignarTarifa(productoId: number, tarifaId: number): Promise<TarifaDeProducto> {
  return apiFetch<TarifaDeProducto>(`${BASE}/productos/${productoId}/tarifa`, { method: 'PUT', json: { tarifaId } })
}

export function listarCombos(): Promise<ComboVista[]> {
  return apiFetch<ComboVista[]>(`${BASE}/combos`)
}

export function crearCombo(combo: GuardarCombo): Promise<ComboVista> {
  return apiFetch<ComboVista>(`${BASE}/combos`, { method: 'POST', idempotente: true, json: combo })
}

export function actualizarCombo(id: number, combo: GuardarCombo & { version: number }): Promise<ComboVista> {
  return apiFetch<ComboVista>(`${BASE}/combos/${id}`, { method: 'PUT', json: combo })
}

export function desactivarCombo(id: number): Promise<void> {
  return apiFetch<void>(`${BASE}/combos/${id}/desactivar`, { method: 'POST', idempotente: true })
}

/** 409 if one of its tarifas was deactivated meanwhile. */
export function reactivarCombo(id: number): Promise<void> {
  return apiFetch<void>(`${BASE}/combos/${id}/reactivar`, { method: 'POST', idempotente: true })
}

/** Contribution margins (price − empanada cost) of active products and combos. */
export function getMargenes(): Promise<MargenesCatalogo> {
  return apiFetch<MargenesCatalogo>(`${BASE}/margenes`)
}

/** Computes a price and stores nothing. */
export function cotizar(pedido: Cotizar): Promise<Cotizacion> {
  return apiFetch<Cotizacion>(`${BASE}/cotizacion`, { method: 'POST', json: pedido })
}
