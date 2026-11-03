import { useCallback } from 'react'
import { useLocation, useNavigate } from 'react-router'

/** Marks a navigation that opens a route-driven dialog from its list. */
export const estadoModal = { modal: true } as const

/**
 * Closes a route-driven dialog. If it was opened from the list inside the app,
 * going back keeps the history clean (opening and closing leave no trace); if
 * the URL was typed or reloaded, it replaces the entry with the list, keeping the filters.
 */
export function useCerrarModal(listaPath: string) {
  const navigate = useNavigate()
  const location = useLocation()
  const vinoDeLaLista = (location.state as { modal?: boolean } | null)?.modal === true

  return useCallback(() => {
    if (vinoDeLaLista) navigate(-1)
    else navigate({ pathname: listaPath, search: location.search }, { replace: true })
  }, [navigate, vinoDeLaLista, listaPath, location.search])
}
