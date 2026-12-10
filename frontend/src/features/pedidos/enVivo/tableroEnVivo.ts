import { useQueryClient } from '@tanstack/react-query'
import { useEffect, useSyncExternalStore } from 'react'
import { useEnLinea } from '../../../app/useConexion'

/**
 * Live board (S2): one subscription for the whole app to GET /api/pedidos/eventos (SSE, §6.3.6 of
 * docs/architecture.md) while someone is logged in and online. Each `pedido` event only says that
 * something changed: "SSE no es la fuente de verdad", so the orders are asked again (every query
 * under `pedidos`, the print queue included), and once more on every (re)connect, which covers what
 * happened while the stream was down. The polling stays as the fallback, slower while the stream is
 * up (useRefrescoPedidos).
 *
 * The free deploy (Vercel → Render) cuts long connections and the server ends a stream after 30 min:
 * the browser reconnects by itself after the server's `retry` (3 s). When it gives up (an answer that
 * is not a stream: 401, 503 because the server is full), this reconnects with a growing wait.
 */

export const URL_EVENTOS = '/api/pedidos/eventos'

// clavesPedidos.todos (../queries), spelled here: that file reads the polling period from this one.
const PEDIDOS = ['pedidos'] as const

export type TipoEventoPedido = 'TOMADO' | 'ESTADO_CAMBIADO' | 'IMPRESO' | 'COBRADO' | 'COBRO_ANULADO' | 'CANCELADO'

/** One `event:pedido` frame: what changed, never the order's data. */
export type EventoPedido = {
  tipo: TipoEventoPedido
  pedidoId: number
  numeroDelDia: number
  /** The order's state after the change. */
  estado: string
  /** The X-Origen of the tab that made the change (api/origen), or null. */
  origen: string | null
}

/** A burst of events (a chain of moves on the board) becomes one refetch. */
export const ESPERA_INVALIDAR_MS = 300
/** The stream counts as down only after this long without it: a reconnect (3 s) does not flip the polling. */
export const GRACIA_CAIDA_MS = 6_000
/** Polling while the stream is up: only a safety net. */
export const REFRESCO_CON_STREAM_MS = 30_000
const ESPERA_REINTENTO_MS = 3_000
const ESPERA_REINTENTO_MAX_MS = 60_000

// ---------- whether the stream is up ----------

let sano = false
const oyentesSalud = new Set<() => void>()

function ponerSano(valor: boolean) {
  if (sano === valor) return
  sano = valor
  for (const avisar of oyentesSalud) avisar()
}

function suscribirSalud(avisar: () => void) {
  oyentesSalud.add(avisar)
  return () => {
    oyentesSalud.delete(avisar)
  }
}

const leerSalud = () => sano

/** True while the live stream is connected (or reconnecting within GRACIA_CAIDA_MS). */
export function useStreamSano(): boolean {
  return useSyncExternalStore(suscribirSalud, leerSalud, () => false)
}

/**
 * The polling period of an orders query: `normalMs` while the stream is down, at least
 * REFRESCO_CON_STREAM_MS while it is up.
 */
export function useRefrescoPedidos(normalMs: number): number {
  return useStreamSano() ? Math.max(normalMs, REFRESCO_CON_STREAM_MS) : normalMs
}

// ---------- the events, for whoever wants to react to them (sound alerts, S3) ----------

const oyentesEventos = new Set<(evento: EventoPedido) => void>()

/** Called with each live event (never with saved or refetched data). Returns the unsubscribe. */
export function suscribirEventosPedido(oyente: (evento: EventoPedido) => void): () => void {
  oyentesEventos.add(oyente)
  return () => {
    oyentesEventos.delete(oyente)
  }
}

function leerEvento(datos: string): EventoPedido | null {
  try {
    const evento = JSON.parse(datos) as Partial<EventoPedido>
    if (typeof evento?.tipo !== 'string' || typeof evento.pedidoId !== 'number') return null
    return {
      tipo: evento.tipo,
      pedidoId: evento.pedidoId,
      numeroDelDia: typeof evento.numeroDelDia === 'number' ? evento.numeroDelDia : 0,
      estado: typeof evento.estado === 'string' ? evento.estado : '',
      origen: typeof evento.origen === 'string' ? evento.origen : null,
    }
  } catch {
    return null
  }
}

// ---------- the subscription ----------

/** Mounted once, only with a session (App): closes on logout and offline, opens again when back. */
export function useTableroEnVivo(): void {
  const queryClient = useQueryClient()
  const enLinea = useEnLinea()

  useEffect(() => {
    if (!enLinea || typeof EventSource === 'undefined') return

    let fuente: EventSource | null = null
    let reintento: ReturnType<typeof setTimeout> | undefined
    let invalidacion: ReturnType<typeof setTimeout> | undefined
    let caida: ReturnType<typeof setTimeout> | undefined
    let espera = ESPERA_REINTENTO_MS

    const invalidar = () => {
      if (invalidacion !== undefined) return
      invalidacion = setTimeout(() => {
        invalidacion = undefined
        void queryClient.invalidateQueries({ queryKey: PEDIDOS })
      }, ESPERA_INVALIDAR_MS)
    }

    const marcarCaida = () => {
      if (caida !== undefined) return
      caida = setTimeout(() => {
        caida = undefined
        ponerSano(false)
      }, GRACIA_CAIDA_MS)
    }

    const abrir = () => {
      reintento = undefined
      // Same origin: the session cookie goes with it, no CORS.
      const actual = new EventSource(URL_EVENTOS)
      fuente = actual
      actual.onopen = () => {
        espera = ESPERA_REINTENTO_MS
        clearTimeout(caida)
        caida = undefined
        ponerSano(true)
        // Whatever changed while it was closed.
        invalidar()
      }
      actual.addEventListener('pedido', (mensaje: MessageEvent<string>) => {
        const evento = leerEvento(mensaje.data)
        if (!evento) return
        for (const oyente of oyentesEventos) oyente(evento)
        invalidar()
      })
      actual.onerror = () => {
        marcarCaida()
        // CONNECTING: the browser retries on its own. CLOSED: it gave up, so retry here, later each time.
        if (actual.readyState !== EventSource.CLOSED) return
        actual.close()
        reintento = setTimeout(abrir, espera)
        espera = Math.min(espera * 2, ESPERA_REINTENTO_MAX_MS)
      }
    }

    abrir()
    return () => {
      fuente?.close()
      clearTimeout(reintento)
      clearTimeout(invalidacion)
      clearTimeout(caida)
      ponerSano(false)
    }
  }, [enLinea, queryClient])
}
