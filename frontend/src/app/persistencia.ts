import { createAsyncStoragePersister } from '@tanstack/query-async-storage-persister'
import type { Query } from '@tanstack/react-query'
import type { PersistQueryClientOptions } from '@tanstack/react-query-persist-client'

/**
 * The query cache saved in this browser (S4): a reload without connection still shows what was
 * loaded. Kept for a day; a new build (buster) drops it, so an old shape never reaches new code.
 * Logging out drops it too (see olvidarDatosGuardados).
 */
export const DURACION_GUARDADO_MS = 24 * 60 * 60 * 1000

const CLAVE_ALMACEN = 'empanadas-ops:consultas'

/** Session of the last user who logged in here: only used to open the app offline (useSesion). */
export const CLAVE_SESION = ['sesion'] as const

const persister = createAsyncStoragePersister({
  storage: typeof window === 'undefined' ? undefined : window.localStorage,
  key: CLAVE_ALMACEN,
})

/**
 * Not saved: what is only right at this moment and could act on its own after a reload.
 * - the print queue: restored, it would print comandas again (the "already printed" set is in memory);
 * - the order screen's data (clock, slots still ahead, stock) and the live price.
 */
function seGuarda(query: Query): boolean {
  if (query.state.status !== 'success') return false
  const [raiz, sub] = query.queryKey
  if (raiz === 'pedidos' && (sub === 'cola-impresion' || sub === 'toma' || sub === 'cotizacion')) return false
  return true
}

export const opcionesPersistencia: Omit<PersistQueryClientOptions, 'queryClient'> = {
  persister,
  maxAge: DURACION_GUARDADO_MS,
  buster: __VERSION_APP__,
  dehydrateOptions: { shouldDehydrateQuery: seGuarda },
}

/** Another person may log in next: nothing of this user stays in the browser. */
export async function olvidarDatosGuardados(): Promise<void> {
  await persister.removeClient()
}
