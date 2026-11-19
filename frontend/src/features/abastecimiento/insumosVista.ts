import { compararConNulosAlFinal, type ColumnaOrden, type Orden } from '../../shared/lib/orden'
import { normalizar } from '../../shared/lib/texto'
import type { Insumo, UnidadBase } from './abastecimientoApi'

export const etiquetaUnidadBase: Record<UnidadBase, string> = {
  GRAMO: 'Gramos (g)',
  MILILITRO: 'Mililitros (ml)',
  UNIDAD: 'Unidades (u)',
}

/** '' = active only (the default, not counted as a filter). */
export type EstadoFiltroInsumos = '' | 'inactivos' | 'todos'

export type FiltrosInsumos = {
  q: string
  unidad: UnidadBase | ''
  costo: 'con' | 'sin' | ''
  estado: EstadoFiltroInsumos
}

export function filtrarInsumos(insumos: Insumo[], filtros: FiltrosInsumos): Insumo[] {
  const texto = normalizar(filtros.q)
  return insumos.filter((insumo) => {
    if (filtros.estado === '' && !insumo.activo) return false
    if (filtros.estado === 'inactivos' && insumo.activo) return false
    if (filtros.unidad && insumo.unidadBase !== filtros.unidad) return false
    // The API sends null (not undefined) before the first purchase: `== null` covers both.
    if (filtros.costo === 'con' && insumo.costoUnitario == null) return false
    if (filtros.costo === 'sin' && insumo.costoUnitario != null) return false
    return !texto || normalizar(insumo.nombre).includes(texto)
  })
}

/**
 * Supplies sort in the browser: the list is not paginated on purpose (a bounded set,
 * and the purchase form and the recipe editor need all of it), so it is all here already.
 */
export type CampoOrdenInsumos = 'nombre' | 'costo' | 'actualizado'

/** Sorted in the browser (see ordenarInsumos); without `orden` in the URL, by name as the API sends them. */
export const COLUMNAS_ORDEN_INSUMOS: readonly ColumnaOrden<CampoOrdenInsumos>[] = [
  { campo: 'nombre', etiqueta: 'Nombre', desc: 'de la Z a la A', asc: 'de la A a la Z' },
  { campo: 'costo', etiqueta: 'Costo', desc: 'de mayor a menor', asc: 'de menor a mayor' },
  { campo: 'actualizado', etiqueta: 'Actualización', desc: 'más recientes primero', asc: 'más antiguos primero' },
]

/**
 * The cost as the column shows it (per kg, per l or per unit), so the order matches
 * what the eye compares. Null before the first purchase.
 */
function costoMostrado(insumo: Insumo): number | null {
  if (insumo.costoUnitario == null) return null
  return insumo.unidadBase === 'UNIDAD' ? insumo.costoUnitario : insumo.costoUnitario * 1000
}

function actualizadoEn(insumo: Insumo): number | null {
  if (!insumo.costoActualizadoEn) return null
  const instante = Date.parse(insumo.costoActualizadoEn)
  return Number.isNaN(instante) ? null : instante
}

/** A sorted copy. Supplies without cost or without purchases go last in both directions; ties by name. */
export function ordenarInsumos(insumos: Insumo[], orden: Orden<CampoOrdenInsumos>): Insumo[] {
  const valores: Record<CampoOrdenInsumos, (insumo: Insumo) => number | string | null> = {
    nombre: (insumo) => insumo.nombre,
    costo: costoMostrado,
    actualizado: actualizadoEn,
  }
  const valor = valores[orden.campo]
  return [...insumos].sort(
    (a, b) =>
      compararConNulosAlFinal(valor(a), valor(b), orden.direccion) ||
      compararConNulosAlFinal(a.nombre, b.nombre, 'asc') ||
      a.id - b.id,
  )
}

export function esUnidadBase(valor: string): valor is UnidadBase {
  return valor === 'GRAMO' || valor === 'MILILITRO' || valor === 'UNIDAD'
}

export function esEstadoInsumos(valor: string): valor is EstadoFiltroInsumos {
  return valor === '' || valor === 'inactivos' || valor === 'todos'
}
