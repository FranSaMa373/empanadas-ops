import { normalizar } from '../../shared/lib/texto'
import type { Insumo, UnidadBase } from './abastecimientoApi'

export const etiquetaUnidadBase: Record<UnidadBase, string> = {
  GRAMO: 'Gramos (g)',
  MILILITRO: 'Mililitros (ml)',
  UNIDAD: 'Unidades (u)',
}

export type FiltrosInsumos = {
  q: string
  unidad: UnidadBase | ''
  costo: 'con' | 'sin' | ''
}

export function filtrarInsumos(insumos: Insumo[], filtros: FiltrosInsumos): Insumo[] {
  const texto = normalizar(filtros.q)
  return insumos.filter((insumo) => {
    if (filtros.unidad && insumo.unidadBase !== filtros.unidad) return false
    // The API sends null (not undefined) before the first purchase: `== null` covers both.
    if (filtros.costo === 'con' && insumo.costoUnitario == null) return false
    if (filtros.costo === 'sin' && insumo.costoUnitario != null) return false
    return !texto || normalizar(insumo.nombre).includes(texto)
  })
}

export function esUnidadBase(valor: string): valor is UnidadBase {
  return valor === 'GRAMO' || valor === 'MILILITRO' || valor === 'UNIDAD'
}
