import { CLAVE_ORDEN, escribirOrden, leerOrden, siguienteOrden, type Orden } from './orden'
import { useFiltrosUrl } from './useFiltrosUrl'

/**
 * The list's sort order, read from and written to `?orden=` like the filters.
 * `ademasBorrar` drops other keys when the order changes (the page: a new order starts at page 1).
 */
export function useOrdenUrl<C extends string>(campos: readonly C[], porDefecto: Orden<C>, ademasBorrar: string[] = []) {
  const { leer, fijar } = useFiltrosUrl()
  const orden = leerOrden(leer(CLAVE_ORDEN), campos, porDefecto)

  const fijarOrden = (nuevo: Orden<C>) => fijar(CLAVE_ORDEN, escribirOrden(nuevo, porDefecto), ademasBorrar)
  /** A click on a column header. */
  const ordenarPor = (campo: C) => fijarOrden(siguienteOrden(orden, campo))

  return { orden, fijarOrden, ordenarPor }
}
