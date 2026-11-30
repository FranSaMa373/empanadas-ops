import { onlineManager, useQueryClient, type QueryClient } from '@tanstack/react-query'
import { useEffect, useSyncExternalStore } from 'react'
import { apiFetch, ApiError } from '../../../api/client'
import { enLinea } from '../../../api/conexion'
import { nuevoUuid } from '../../../api/idempotencia'
import { ENCABEZADO_ORIGEN, idDePestania } from '../../../api/origen'
import { mensajeDeError } from '../../../shared/lib/errores'
import type { EstadoPedido, PedidoVista } from './comandasApi'
import { tituloPedido } from './comandasVista'
import { clavesComandas } from './queries'
import { estadoAnterior, type Movimiento } from './tableroVista'

/**
 * Board moves made without connection (S5): "si un pedido lo cambias de estado tampoco haga drama y
 * lo envie". Only state moves of the kanban are queued; everything else stays refused (S4). The
 * queue lives in localStorage, so a reload keeps it; each step has its own Idempotency-Key, fixed
 * when it is queued, so sending it again after a cut never applies it twice. The board shows the
 * cached orders with the queued moves applied on top (conMovimientosPendientes).
 *
 * The first print (Pendiente → En preparación of an order never printed) is not queued: printing
 * marks the order on the server, so it needs the connection.
 */
export const MENSAJE_PRIMERA_IMPRESION =
  'Sin conexión: para pasarlo a En preparación hay que imprimir la comanda, y eso necesita conexión. Probá cuando vuelva.'

type Paso = Exclude<Movimiento, 'imprimir'>

/** One move of one card (a drag over several columns is several steps), in the order it was made. */
export type MovimientoPendiente = {
  pedidoId: number
  /** "N° 41 · María", for the notice if the server refuses it. */
  titulo: string
  /** The tab that made it (X-Origen), so its own live events stay its own. */
  origen: string
  pasos: { paso: Paso; clave: string }[]
}

/** A queued move the server refused when it was sent: which order and why. */
export type RechazoPendiente = { clave: string; titulo: string; mensaje: string }

const CLAVE = 'empanadas-ops:movimientos-pendientes'

function leer(crudo: string | null): MovimientoPendiente[] {
  try {
    const cola: unknown = JSON.parse(crudo ?? '[]')
    return Array.isArray(cola) ? (cola as MovimientoPendiente[]) : []
  } catch {
    return []
  }
}

function leerGuardado(): MovimientoPendiente[] {
  try {
    return leer(localStorage.getItem(CLAVE))
  } catch {
    return []
  }
}

let cola: MovimientoPendiente[] = typeof window === 'undefined' ? [] : leerGuardado()
let rechazos: RechazoPendiente[] = []
const oyentes = new Set<() => void>()
const avisar = () => oyentes.forEach((o) => o())

function guardar(nueva: MovimientoPendiente[]) {
  cola = nueva
  try {
    if (nueva.length) localStorage.setItem(CLAVE, JSON.stringify(nueva))
    else localStorage.removeItem(CLAVE)
  } catch {
    // No storage: the queue lasts this page load.
  }
  avisar()
}

// Another tab of this browser queued or sent moves: same queue.
if (typeof window !== 'undefined') {
  window.addEventListener('storage', (e) => {
    if (e.key !== CLAVE && e.key !== null) return
    cola = leerGuardado()
    avisar()
  })
}

function suscribir(oyente: () => void) {
  oyentes.add(oyente)
  return () => oyentes.delete(oyente)
}

export function useMovimientosPendientes(): MovimientoPendiente[] {
  return useSyncExternalStore(suscribir, () => cola, () => cola)
}

export function useRechazosPendientes(): RechazoPendiente[] {
  return useSyncExternalStore(suscribir, () => rechazos, () => rechazos)
}

export function cantidadPendiente(): number {
  return cola.length
}

export function descartarRechazo(clave: string): void {
  rechazos = rechazos.filter((r) => r.clave !== clave)
  avisar()
}

/** Logout (or a session that ended): nothing of this user is sent later. */
export function vaciarMovimientos(): void {
  rechazos = []
  guardar([])
}

/** Offline, or earlier moves still waiting: a new move goes behind them, so they arrive in order. */
export function hayQueEncolar(): boolean {
  return !enLinea() || cola.length > 0
}

/** Queues a move; false (nothing queued) when it needs the first print. Online, it is sent right away. */
export function encolarMovimiento(
  pedido: Pick<PedidoVista, 'id' | 'numero' | 'nombre'>,
  pasos: readonly Movimiento[],
  queryClient: QueryClient,
): boolean {
  if (pasos.length === 0 || pasos.includes('imprimir')) return false
  const nuevo: MovimientoPendiente = {
    pedidoId: pedido.id,
    titulo: tituloPedido(pedido),
    origen: idDePestania(),
    pasos: (pasos as Paso[]).map((paso) => ({ paso, clave: nuevoUuid() })),
  }
  guardar([...cola, nuevo])
  void enviarPendientes(queryClient)
  return true
}

function despues(estado: EstadoPedido, paso: Paso): EstadoPedido {
  switch (paso) {
    case 'listo':
      return 'PARA_RETIRAR'
    case 'retirado':
      return 'RETIRADO'
    case 'preparar':
      return 'EN_PREPARACION'
    case 'volver':
      return estadoAnterior(estado) ?? estado
  }
}

/** The orders as they will be once the queue is sent: what the board shows meanwhile. */
export function conMovimientosPendientes(
  pedidos: readonly PedidoVista[],
  pendientes: readonly MovimientoPendiente[],
): PedidoVista[] {
  if (pendientes.length === 0) return pedidos as PedidoVista[]
  return pedidos.map((p) => {
    const estado = pendientes
      .filter((m) => m.pedidoId === p.id)
      .flatMap((m) => m.pasos)
      .reduce((e, { paso }) => despues(e, paso), p.estado)
    return estado === p.estado ? p : { ...p, estado }
  })
}

let enviando = false

/**
 * Sends the queue in order, one step at a time. A success replaces that order in the list; a
 * rejection (409 or another 4xx) drops that move and the later ones of the same order (they were
 * made on top of it), so the card goes back to what the server says, and keeps why. No connection,
 * a 5xx or an ended session (401) stops here: the rest waits for the next reconnect.
 */
export async function enviarPendientes(queryClient: QueryClient): Promise<void> {
  if (enviando) return
  enviando = true
  let cambio = false
  try {
    while (enLinea() && cola.length > 0) {
      const [movimiento] = cola
      const [{ paso, clave }] = movimiento.pasos
      try {
        const pedido = await apiFetch<PedidoVista>(`/api/pedidos/${movimiento.pedidoId}/${paso}`, {
          method: 'POST',
          claveIdempotencia: clave,
          headers: { [ENCABEZADO_ORIGEN]: movimiento.origen },
        })
        guardar(
          cola
            .map((m) => ({ ...m, pasos: m.pasos.filter((p) => p.clave !== clave) }))
            .filter((m) => m.pasos.length > 0),
        )
        queryClient.setQueryData<PedidoVista[]>(clavesComandas.noche, (lista) =>
          lista?.map((p) => (p.id === pedido.id ? pedido : p)),
        )
      } catch (error) {
        if (!(error instanceof ApiError) || error.status === 401 || error.status >= 500) break
        rechazos = [...rechazos, { clave, titulo: movimiento.titulo, mensaje: mensajeDeError(error) }]
        guardar(cola.filter((m) => m.pedidoId !== movimiento.pedidoId))
      }
      cambio = true
    }
  } finally {
    enviando = false
    if (cambio) await queryClient.invalidateQueries({ queryKey: clavesComandas.todos })
  }
}

/** Sends the queue when the session starts online and each time the connection comes back. */
export function useEnviarMovimientosPendientes(): void {
  const queryClient = useQueryClient()
  useEffect(() => {
    void enviarPendientes(queryClient)
    return onlineManager.subscribe((online) => {
      if (online) void enviarPendientes(queryClient)
    })
  }, [queryClient])
}
