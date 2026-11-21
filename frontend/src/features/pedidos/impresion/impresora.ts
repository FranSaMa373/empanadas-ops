import { flushSync } from 'react-dom'
import { ApiError } from '../../../api/client'
import { mensajeDeError } from '../../../shared/lib/errores'
import { marcarImpreso, type Comanda, type Pedido } from '../pedidosApi'

/**
 * Prints comandas through the browser (S2, S6), one at a time.
 *
 * How it prints: the comanda is rendered into the print-only area (<AreaImpresion />, mounted once
 * in the layout; `@media print` in index.css hides the app and sizes the page to the 80 mm roll),
 * then `window.print()` opens the print dialog, which blocks until it closes. After it returns the
 * order is marked printed (TOMADO → EN_PREPARACION, its empanadas leave stock).
 *
 * Printing on its own (no dialog): open the counter PC's Chrome with kiosk printing, with the
 * thermal printer as the system default printer and its paper set to 80 mm, e.g.
 *   google-chrome --kiosk --kiosk-printing http://<server>/pedidos/nuevo
 * `--kiosk-printing` sends window.print() straight to the default printer, so the queue below
 * prints new orders by itself (S6: "La idea es que si se imprima sola"). Without the flag every
 * comanda shows the dialog and the person confirms it.
 *
 * Only one counter PC should keep a screen with the queue open: the backend has no "claim" for a
 * queued order, so two open queues would print the same comanda twice.
 */

/** What the area shows; the last comanda stays (hidden on screen) so a reprint check can see it. */
let actual: Comanda | null = null
const oyentes = new Set<() => void>()
/** Orders already printed or queued in this session: the queue never prints them again. */
const vistos = new Set<number>()
/**
 * Printed on paper but the server did not confirm it (network or 5xx): id → order number, retried
 * by the queue (never reprinted).
 */
const sinConfirmar = new Map<number, number>()
/** Who shows the notices of comandas printed for an order that was no longer printable (409/404). */
const oyentesRechazo = new Set<(texto: string) => void>()
/** Prints run one after the other: a second comanda waits for the first dialog to close. */
let cadena: Promise<unknown> = Promise.resolve()
/** While an order is being created on this screen the queue holds off, so it is never printed twice. */
let creando = 0

export function suscribirImpresora(oyente: () => void): () => void {
  oyentes.add(oyente)
  return () => oyentes.delete(oyente)
}

export function comandaEnArea(): Comanda | null {
  return actual
}

function mostrar(comanda: Comanda) {
  actual = comanda
  // Render the ticket now, before window.print() takes its snapshot of the page.
  flushSync(() => oyentes.forEach((avisar) => avisar()))
}

export type ResultadoImpresion = {
  /** The order after printing: avisosStock holds the stock warnings of S3, if any. */
  pedido: Pedido
  /** The paper came out but the server could not be told; the queue keeps retrying. */
  sinConfirmar: boolean
  /** The paper came out but the order was no longer printable (409/404): the notice, not retried. */
  rechazo: string | null
}

export function suscribirRechazos(oyente: (texto: string) => void): () => void {
  oyentesRechazo.add(oyente)
  return () => oyentesRechazo.delete(oyente)
}

/** Only a lost connection or a server failure is worth retrying; 409/404 say the order changed. */
function esReintentable(error: unknown): boolean {
  return !(error instanceof ApiError) || error.status >= 500
}

/**
 * The mark failed for good: drop it from the retries and tell it once. The paper is already out
 * and the order stays seen, so it is never printed again in this session.
 */
function rechazar(id: number, numero: number, error: unknown): string {
  sinConfirmar.delete(id)
  const texto = `La comanda N° ${numero} salió impresa, pero el pedido ya no estaba para imprimir: ${mensajeDeError(error)}`
  oyentesRechazo.forEach((avisar) => avisar(texto))
  return texto
}

/**
 * Prints the comanda (both copies) and, if it was waiting in TOMADO, marks it printed. Reprinting
 * an order already in preparation or later only prints. Never rejects for the marking: the paper
 * is already out, so a failed mark is retried later instead of printing again.
 */
export function imprimirComanda(comanda: Comanda): Promise<ResultadoImpresion> {
  const id = comanda.pedido.id
  vistos.add(id)
  const trabajo = cadena.then(async (): Promise<ResultadoImpresion> => {
    mostrar(comanda)
    window.print()
    if (comanda.pedido.estado !== 'TOMADO') return { pedido: comanda.pedido, sinConfirmar: false, rechazo: null }
    try {
      const pedido = await marcarImpreso(id)
      sinConfirmar.delete(id)
      return { pedido, sinConfirmar: false, rechazo: null }
    } catch (error) {
      if (!esReintentable(error)) {
        return { pedido: comanda.pedido, sinConfirmar: false, rechazo: rechazar(id, comanda.pedido.numero, error) }
      }
      sinConfirmar.set(id, comanda.pedido.numero)
      return { pedido: comanda.pedido, sinConfirmar: true, rechazo: null }
    }
  })
  cadena = trabajo.catch(() => undefined)
  return trabajo
}

/** Whether the queue may print this order: not seen in this session and no order being created here. */
export function puedeImprimirDeLaCola(id: number): boolean {
  return creando === 0 && !vistos.has(id)
}

export function colaEnPausa(): boolean {
  return creando > 0
}

/**
 * Wraps the creation of an order on this screen: the queue skips its tick meanwhile and the new
 * order is registered as seen before the queue can find it, so it prints exactly once.
 */
export async function mientrasSeCrea<T extends { id: number }>(crear: () => Promise<T>): Promise<T> {
  creando++
  try {
    const creado = await crear()
    vistos.add(creado.id)
    return creado
  } finally {
    creando--
  }
}

/** The comanda could not be fetched after creating the order: let the queue print it instead. */
export function dejarALaCola(id: number): void {
  vistos.delete(id)
}

/**
 * Retries telling the server about comandas already on paper (network/5xx failures only); returns
 * the orders it confirmed. A 409/404 ends the retries with one notice (see suscribirRechazos).
 */
export async function confirmarPendientes(): Promise<Pedido[]> {
  const confirmados: Pedido[] = []
  for (const [id, numero] of [...sinConfirmar]) {
    try {
      confirmados.push(await marcarImpreso(id))
      sinConfirmar.delete(id)
    } catch (error) {
      // Still offline or the server failing: try again on the next tick. The order changed
      // (cancelled, gone): stop and say it once.
      if (!esReintentable(error)) rechazar(id, numero, error)
    }
  }
  return confirmados
}
