import { compararConNulosAlFinal, type ColumnaOrden, type Orden } from '../../shared/lib/orden'
import { normalizar } from '../../shared/lib/texto'
import { etiquetaCategoria, etiquetaFrecuencia, type Categoria, type CostoFijoFila, type Frecuencia } from './finanzasApi'

/**
 * Filters and order of the fixed costs list, applied in the browser: one shop has a handful
 * of fixed costs, so the screen fetches all of them once (?estado=TODOS) and derives the view.
 */

/** URL keys of the filters ("orden" is the order's, see useOrdenUrl). */
export const CLAVES_FILTRO_COSTOS = ['q', 'categoria', 'frecuencia', 'estado']

/** '' = active only (the default, not counted as a filter). */
export type EstadoFiltroCostos = '' | 'inactivos' | 'todos'

export type FiltrosCostos = {
  q: string
  categoria: Categoria | ''
  frecuencia: Frecuencia | ''
  estado: EstadoFiltroCostos
}

export function esCategoria(valor: string): valor is Categoria {
  return Object.hasOwn(etiquetaCategoria, valor)
}

export function esFrecuencia(valor: string): valor is Frecuencia {
  return Object.hasOwn(etiquetaFrecuencia, valor)
}

export function esEstadoCostos(valor: string): valor is EstadoFiltroCostos {
  return valor === '' || valor === 'inactivos' || valor === 'todos'
}

/** How many filters differ from the default view (for the "Filtros" button's badge). */
export function filtrosActivos(filtros: FiltrosCostos): number {
  return (filtros.q ? 1 : 0) + (filtros.categoria ? 1 : 0) + (filtros.frecuencia ? 1 : 0) + (filtros.estado ? 1 : 0)
}

/** The search ignores case and accents: "credito" finds "Crédito". */
export function filtrarCostos(costos: CostoFijoFila[], filtros: FiltrosCostos): CostoFijoFila[] {
  const texto = normalizar(filtros.q)
  return costos.filter((costo) => {
    if (filtros.estado === '' && !costo.activo) return false
    if (filtros.estado === 'inactivos' && costo.activo) return false
    if (filtros.categoria && costo.categoria !== filtros.categoria) return false
    if (filtros.frecuencia && costo.frecuencia !== filtros.frecuencia) return false
    return !texto || normalizar(costo.concepto).includes(texto)
  })
}

export type CampoOrdenCostos = 'concepto' | 'monto' | 'semana' | 'mes'

export const COLUMNAS_ORDEN_COSTOS: readonly ColumnaOrden<CampoOrdenCostos>[] = [
  { campo: 'concepto', etiqueta: 'Concepto', desc: 'de la Z a la A', asc: 'de la A a la Z' },
  { campo: 'monto', etiqueta: 'Monto', desc: 'de mayor a menor', asc: 'de menor a mayor' },
  { campo: 'semana', etiqueta: 'Por semana', desc: 'de mayor a menor', asc: 'de menor a mayor' },
  { campo: 'mes', etiqueta: 'Por mes', desc: 'de mayor a menor', asc: 'de menor a mayor' },
]

export const ORDEN_COSTOS_POR_DEFECTO: Orden<CampoOrdenCostos> = { campo: 'concepto', direccion: 'asc' }

/** A sorted copy; ties by id, so the order never jumps between renders. */
export function ordenarCostos(costos: CostoFijoFila[], orden: Orden<CampoOrdenCostos>): CostoFijoFila[] {
  const valores: Record<CampoOrdenCostos, (costo: CostoFijoFila) => number | string> = {
    concepto: (costo) => costo.concepto,
    monto: (costo) => costo.montoActual,
    semana: (costo) => costo.semanal,
    mes: (costo) => costo.mensual,
  }
  const valor = valores[orden.campo]
  return [...costos].sort((a, b) => compararConNulosAlFinal(valor(a), valor(b), orden.direccion) || a.id - b.id)
}

/**
 * What the filtered active rows cost per week and per month (inactive ones never count).
 * The sum of each row's rounded amounts: it can differ by a few centavos from the
 * backend's totals, which round once over the exact yearly amounts.
 */
export function sumaFiltrada(costos: CostoFijoFila[]): { cantidad: number; semanal: number; mensual: number } {
  const activos = costos.filter((c) => c.activo)
  return {
    cantidad: activos.length,
    semanal: activos.reduce((suma, c) => suma + c.semanal, 0),
    mensual: activos.reduce((suma, c) => suma + c.mensual, 0),
  }
}
