import { useCallback } from 'react'
import { useSearchParams } from 'react-router'

/**
 * Filter state lives in the URL query (?q=harina&estado=todas): it survives a
 * reload, can be shared, and the back button behaves. Empty values are removed.
 * Changes replace the history entry so typing does not fill the back stack.
 */
export function useFiltrosUrl() {
  const [params, setParams] = useSearchParams()

  const leer = useCallback((clave: string) => params.get(clave) ?? '', [params])

  /** Sets one value; `ademasBorrar` drops other keys in the same step (e.g. the page when a filter changes). */
  const fijar = useCallback(
    (clave: string, valor: string, ademasBorrar: string[] = []) => {
      setParams(
        (previos) => {
          const siguientes = new URLSearchParams(previos)
          if (valor) siguientes.set(clave, valor)
          else siguientes.delete(clave)
          for (const otra of ademasBorrar) siguientes.delete(otra)
          return siguientes
        },
        { replace: true },
      )
    },
    [setParams],
  )

  const limpiar = useCallback(
    (claves: string[]) => {
      setParams(
        (previos) => {
          const siguientes = new URLSearchParams(previos)
          for (const clave of claves) siguientes.delete(clave)
          return siguientes
        },
        { replace: true },
      )
    },
    [setParams],
  )

  return { leer, fijar, limpiar }
}
