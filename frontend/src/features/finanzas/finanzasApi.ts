import { apiFetch } from '../../api/client'
import type { components } from '../../api/schema'

// Types come from the backend's OpenAPI: if Java changes, this stops compiling. Amounts in centavos.
/** A fixed cost in the list: its current amount (in its own frequency) and that amount per week and per month. */
export type CostoFijoFila = components['schemas']['CostoFijoFila']
/** The same plus every amount it had, newest first. */
export type CostoFijoDetalle = components['schemas']['CostoFijoDetalle']
export type MontoHistorico = components['schemas']['MontoHistorico']
export type ResumenCostosFijos = components['schemas']['ResumenCostosFijos']
export type TotalCategoria = components['schemas']['TotalCategoria']
export type EquilibrioVista = components['schemas']['EquilibrioVista']
export type EscenarioEquilibrio = components['schemas']['EscenarioEquilibrio']
export type ConfiguracionFinanzas = components['schemas']['ConfiguracionFinanzas']
export type Categoria = CostoFijoFila['categoria']
export type Frecuencia = CostoFijoFila['frecuencia']
export type CrearCostoFijo = components['schemas']['CrearCostoFijoRequest']
export type ActualizarCostoFijo = components['schemas']['ActualizarCostoFijoRequest']
export type AgregarMonto = components['schemas']['AgregarMontoRequest']

/** In the backend's order (the summary's categories come in this order too). */
export const etiquetaCategoria: Record<Categoria, string> = {
  SERVICIOS: 'Servicios',
  ALQUILER: 'Alquiler',
  SUELDOS: 'Sueldos',
  MANTENIMIENTO: 'Mantenimiento',
  PUBLICIDAD: 'Publicidad',
  IMPUESTOS: 'Impuestos',
  OTROS: 'Otros',
}

export const etiquetaFrecuencia: Record<Frecuencia, string> = {
  SEMANAL: 'Semanal',
  QUINCENAL: 'Quincenal',
  MENSUAL: 'Mensual',
  BIMESTRAL: 'Bimestral',
  ANUAL: 'Anual',
}

/** Payments a year, as the backend counts them (QUINCENAL = 24): only for the form's preview. */
export const pagosPorAnio: Record<Frecuencia, number> = { SEMANAL: 52, QUINCENAL: 24, MENSUAL: 12, BIMESTRAL: 6, ANUAL: 1 }

const BASE = '/api/finanzas'

/** Every cost, active or not: the screen filters and counts the inactive ones itself. */
export function listarCostosFijos(): Promise<CostoFijoFila[]> {
  return apiFetch<CostoFijoFila[]>(`${BASE}/costos-fijos?estado=TODOS`)
}

export function getCostoFijo(id: number): Promise<CostoFijoDetalle> {
  return apiFetch<CostoFijoDetalle>(`${BASE}/costos-fijos/${id}`)
}

export function crearCostoFijo(costo: CrearCostoFijo): Promise<CostoFijoDetalle> {
  return apiFetch<CostoFijoDetalle>(`${BASE}/costos-fijos`, { method: 'POST', idempotente: true, json: costo })
}

/** Concept, category and frequency; the amount changes through agregarMonto. 409 on a stale version. */
export function actualizarCostoFijo(id: number, costo: ActualizarCostoFijo): Promise<CostoFijoDetalle> {
  return apiFetch<CostoFijoDetalle>(`${BASE}/costos-fijos/${id}`, { method: 'PUT', json: costo })
}

/** A new amount; the previous ones stay in the history. 409 when that date already has one. */
export function agregarMonto(id: number, monto: AgregarMonto): Promise<CostoFijoDetalle> {
  return apiFetch<CostoFijoDetalle>(`${BASE}/costos-fijos/${id}/montos`, { method: 'POST', idempotente: true, json: monto })
}

export function desactivarCostoFijo(id: number): Promise<void> {
  return apiFetch<void>(`${BASE}/costos-fijos/${id}/desactivar`, { method: 'POST', idempotente: true })
}

export function reactivarCostoFijo(id: number): Promise<void> {
  return apiFetch<void>(`${BASE}/costos-fijos/${id}/reactivar`, { method: 'POST', idempotente: true })
}

/** Active costs per week and per month, in total and per category. */
export function getResumen(): Promise<ResumenCostosFijos> {
  return apiFetch<ResumenCostosFijos>(`${BASE}/resumen`)
}

/** The business settings of finanzas: days open a week. */
export function getConfiguracionFinanzas(): Promise<ConfiguracionFinanzas> {
  return apiFetch<ConfiguracionFinanzas>(`${BASE}/configuracion`)
}

/** Days open a week, 1 to 7. */
export function actualizarDiasAbiertos(diasAbiertos: number): Promise<ConfiguracionFinanzas> {
  return apiFetch<ConfiguracionFinanzas>(`${BASE}/configuracion`, { method: 'PUT', json: { diasAbiertos } })
}

/** Dozens to sell to cover the fixed costs, from the product that leaves the most to the least. */
export function getEquilibrio(): Promise<EquilibrioVista> {
  return apiFetch<EquilibrioVista>(`${BASE}/equilibrio`)
}
