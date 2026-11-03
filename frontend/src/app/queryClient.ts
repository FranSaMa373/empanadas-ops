import { QueryClient } from '@tanstack/react-query'
import { ApiError } from '../api/client'

/**
 * Server-state cache shared by the whole app.
 * - staleTime: data is considered fresh for 30 s, so moving between screens
 *   does not refetch every time.
 * - retry: network hiccups are retried once; 4xx answers are never retried
 *   (a 403 or 404 will not change by asking again).
 */
export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      retry: (fallos, error) => !(error instanceof ApiError && error.status < 500) && fallos < 1,
    },
    mutations: {
      retry: false,
    },
  },
})
