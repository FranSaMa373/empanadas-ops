import { onlineManager } from '@tanstack/react-query'

/** The one sentence every refused action shows while offline (S4): short, and says nothing was saved. */
export const MENSAJE_SIN_CONEXION = 'Sin conexión: no se hizo ningún cambio. Probá de nuevo cuando vuelva.'

/** A request refused before leaving the browser because there is no connection. Nothing was sent. */
export class SinConexionError extends Error {
  constructor() {
    super(MENSAJE_SIN_CONEXION)
    this.name = 'SinConexionError'
  }
}

/**
 * TanStack's onlineManager starts "online" and only listens to the online/offline events, so a
 * reload without connection would think it is online and turn every restored query into an error.
 * Seed it from the browser once, before anything asks.
 */
if (typeof navigator !== 'undefined') onlineManager.setOnline(navigator.onLine)

export function enLinea(): boolean {
  return onlineManager.isOnline()
}

/** The request never reached the server (offline, DNS, connection cut): fetch rejects with a TypeError. */
export function esFallaDeRed(error: unknown): boolean {
  return error instanceof SinConexionError || error instanceof TypeError
}

/**
 * Guard of every API request (S4): offline, nothing is sent, so no action is half-saved and no
 * request hangs. Queries never get here offline (networkMode 'online' pauses them on the cache);
 * mutations do (networkMode 'always'), and fail at once with MENSAJE_SIN_CONEXION.
 *
 * S5: kanban state moves made offline never get here: the board queues them in front of this guard
 * (features/pedidos/comandas/movimientosPendientes) and sends them once back online. This function
 * stays a plain refusal for everything else.
 */
export function exigirConexion(): void {
  if (!enLinea()) throw new SinConexionError()
}
