import { QueryClient } from '@tanstack/react-query'
import { ApiError } from '../api/client'
import { DURACION_GUARDADO_MS } from './persistencia'

/**
 * Server-state cache shared by the whole app.
 * - staleTime: data is considered fresh for 30 s, so moving between screens
 *   does not refetch every time.
 * - retry: network hiccups are retried once; 4xx answers are never retried
 *   (a 403 or 404 will not change by asking again).
 * - gcTime: as long as the saved copy (S4), so what was loaded stays to be read offline.
 *   Queries keep networkMode 'online': offline they pause and keep their data (no error screen),
 *   and refetch when the connection comes back.
 * - mutations run even offline ('always') so the API guard refuses them at once with a clear
 *   message, instead of TanStack pausing them silently until the connection returns.
 */
export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      gcTime: DURACION_GUARDADO_MS,
      retry: (fallos, error) => !(error instanceof ApiError && error.status < 500) && fallos < 1,
    },
    mutations: {
      retry: false,
      networkMode: 'always',
    },
  },
})
