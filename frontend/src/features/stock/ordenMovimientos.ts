import type { ColumnaOrden, Orden } from '../../shared/lib/orden'

/**
 * Sorted by the server (see OrdenMovimiento). The item and the user are names from other modules,
 * added after the page is read, so the database cannot sort by them: those columns have no arrow.
 */
export type CampoOrden = 'fecha' | 'tipo' | 'origen' | 'cantidad' | 'saldo'
export const COLUMNAS_ORDEN: readonly ColumnaOrden<CampoOrden>[] = [
  { campo: 'fecha', etiqueta: 'Fecha', desc: 'más nuevos primero', asc: 'más viejos primero' },
  { campo: 'tipo', etiqueta: 'Tipo', desc: 'ingresos primero', asc: 'egresos primero' },
  { campo: 'origen', etiqueta: 'Origen', desc: 'de la Z a la A', asc: 'de la A a la Z' },
  { campo: 'cantidad', etiqueta: 'Cantidad', desc: 'de mayor a menor', asc: 'de menor a mayor' },
  { campo: 'saldo', etiqueta: 'Saldo', desc: 'de mayor a menor', asc: 'de menor a mayor' },
]
export const CAMPOS_ORDEN = COLUMNAS_ORDEN.map((c) => c.campo)
export const ORDEN_POR_DEFECTO: Orden<CampoOrden> = { campo: 'fecha', direccion: 'desc' }
