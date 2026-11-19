/**
 * Sort order of a list, kept in the URL like the filters: `?orden=fecha-desc`.
 * One column at a time. The first click on a column sorts it descending
 * ("de mayor a menor"); clicking it again flips the direction.
 */

export type Direccion = 'asc' | 'desc'

export type Orden<C extends string> = { campo: C; direccion: Direccion }

/** A sortable column as the phone "Ordenar por" select offers it, with both directions in words. */
export type ColumnaOrden<C extends string> = { campo: C; etiqueta: string; desc: string; asc: string }

/** The URL key every sortable list uses. */
export const CLAVE_ORDEN = 'orden'

/** "fecha-desc" -> { campo: 'fecha', direccion: 'desc' }; anything unknown -> the default. */
export function leerOrden<C extends string>(valor: string, campos: readonly C[], porDefecto: Orden<C>): Orden<C> {
  const separador = valor.lastIndexOf('-')
  const campo = valor.slice(0, separador)
  const direccion = valor.slice(separador + 1)
  if ((campos as readonly string[]).includes(campo) && (direccion === 'asc' || direccion === 'desc')) {
    return { campo: campo as C, direccion }
  }
  return porDefecto
}

/** The URL value; the default order writes nothing, so the plain URL keeps meaning "as always". */
export function escribirOrden<C extends string>(orden: Orden<C>, porDefecto: Orden<C>): string {
  return orden.campo === porDefecto.campo && orden.direccion === porDefecto.direccion
    ? ''
    : `${orden.campo}-${orden.direccion}`
}

/** What a click on a column header does: a new column starts descending, the same one flips. */
export function siguienteOrden<C extends string>(actual: Orden<C>, campo: C): Orden<C> {
  if (actual.campo !== campo) return { campo, direccion: 'desc' }
  return { campo, direccion: actual.direccion === 'desc' ? 'asc' : 'desc' }
}

/** The direction a column header shows: only the column that sorts the list has one. */
export function direccionDe<C extends string>(orden: Orden<C>, campo: C): Direccion | null {
  return orden.campo === campo ? orden.direccion : null
}

/** The API's form of the order: "fecha,desc". */
export function ordenApi<C extends string>(orden: Orden<C>): string {
  return `${orden.campo},${orden.direccion}`
}

/**
 * Compares two values for a sort in the browser. Missing values (null) go last
 * in both directions: "sin costo" never wins "de mayor a menor" nor "de menor a mayor".
 */
export function compararConNulosAlFinal(
  a: number | string | null,
  b: number | string | null,
  direccion: Direccion,
): number {
  if (a == null || b == null) return a == null ? (b == null ? 0 : 1) : -1
  const resultado =
    typeof a === 'string' && typeof b === 'string'
      ? a.localeCompare(b, 'es', { sensitivity: 'base' })
      : Number(a) - Number(b)
  return direccion === 'asc' ? resultado : -resultado
}
