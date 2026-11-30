import { onlineManager, useQueryClient } from '@tanstack/react-query'
import { useCallback, useSyncExternalStore } from 'react'

const enLineaAhora = () => onlineManager.isOnline()

/** Whether the browser has a connection, as TanStack sees it (the same switch that pauses queries). */
export function useEnLinea(): boolean {
  return useSyncExternalStore(onlineManager.subscribe.bind(onlineManager), enLineaAhora, () => true)
}

/** When the newest data in the cache arrived (ms), or 0 when nothing was ever loaded. */
export function useUltimaActualizacion(): number {
  const cache = useQueryClient().getQueryCache()
  const suscribir = useCallback((avisar: () => void) => cache.subscribe(avisar), [cache])
  const leer = useCallback(
    () => cache.getAll().reduce((ultima, q) => Math.max(ultima, q.state.dataUpdatedAt), 0),
    [cache],
  )
  return useSyncExternalStore(suscribir, leer, () => 0)
}
