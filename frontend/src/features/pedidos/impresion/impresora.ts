import { flushSync } from 'react-dom'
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
/** Printed on paper but the server did not confirm it: retried by the queue (never reprinted). */
const sinConfirmar = new Set<number>()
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
    if (comanda.pedido.estado !== 'TOMADO') return { pedido: comanda.pedido, sinConfirmar: false }
    try {
      const pedido = await marcarImpreso(id)
      sinConfirmar.delete(id)
      return { pedido, sinConfirmar: false }
    } catch {
      sinConfirmar.add(id)
      return { pedido: comanda.pedido, sinConfirmar: true }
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

/** Retries telling the server about comandas already on paper; returns the orders it confirmed. */
export async function confirmarPendientes(): Promise<Pedido[]> {
  const confirmados: Pedido[] = []
  for (const id of [...sinConfirmar]) {
    try {
      confirmados.push(await marcarImpreso(id))
      sinConfirmar.delete(id)
    } catch {
      // Still offline or the order changed (e.g. cancelled): try again on the next tick.
    }
  }
  return confirmados
}
