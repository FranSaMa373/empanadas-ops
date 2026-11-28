import { useSyncExternalStore } from 'react'
import type { ResultadoImpresion } from '../impresion/impresora'

/**
 * The confirmation of the last comanda printed from the "Tomar pedido" dialog (S13 a): the dialog
 * closes after a successful print and the Pedidos page underneath shows this notice until it is
 * dismissed (or the next print replaces it). Kept in the module, not in the dialog, because the
 * dialog unmounts when it closes.
 */
export type AvisoImpresion = {
  /** "Pedido N° 41 impreso para María (local y cocina)." */
  texto: string
  /** Something to look at: stock warnings, or the server not told yet. */
  tono: 'ok' | 'falta'
  /** S3 stock warnings of the order, one per line. */
  avisosStock: readonly string[]
}

let actual: AvisoImpresion | null = null
const oyentes = new Set<() => void>()

function avisar() {
  oyentes.forEach((o) => o())
}

export function avisoDeImpresion(r: ResultadoImpresion): AvisoImpresion {
  const p = r.pedido
  const para = p.nombre ? ` para ${p.nombre}` : ''
  const base = `Pedido N° ${p.numero} impreso${para} (local y cocina).`
  // A rejected mark is explained by <AvisosRechazo /> on the same page.
  if (r.sinConfirmar) {
    return { tono: 'falta', texto: `${base} No se pudo avisar al sistema: se reintenta solo.`, avisosStock: p.avisosStock }
  }
  return { tono: r.rechazo || p.avisosStock.length ? 'falta' : 'ok', texto: base, avisosStock: p.avisosStock }
}

export function publicarAvisoImpresion(aviso: AvisoImpresion): void {
  actual = aviso
  avisar()
}

export function descartarAvisoImpresion(): void {
  actual = null
  avisar()
}

function suscribir(oyente: () => void): () => void {
  oyentes.add(oyente)
  return () => oyentes.delete(oyente)
}

export function useAvisoImpresion(): AvisoImpresion | null {
  return useSyncExternalStore(suscribir, () => actual)
}
