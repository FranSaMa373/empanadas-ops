import type { EstadoPedido, PedidoLineaVista, PedidoVista } from './comandasApi'

/** One column of the Pedidos board (S13, L18): one per preparation state, left to right. */
export type ColumnaTablero = 'TOMADO' | 'EN_PREPARACION' | 'PARA_RETIRAR' | 'RETIRADO' | 'CANCELADO'

/** Dot tone of each column head (never color alone: the name and the count go with it). */
export type TonoColumna = 'quieto' | 'atento' | 'listo' | 'fuera'

export const COLUMNAS: readonly { id: ColumnaTablero; titulo: string; tono: TonoColumna }[] = [
  { id: 'TOMADO', titulo: 'Pendiente', tono: 'quieto' },
  { id: 'EN_PREPARACION', titulo: 'En preparación', tono: 'atento' },
  { id: 'PARA_RETIRAR', titulo: 'Para retirar / En camino', tono: 'listo' },
  { id: 'RETIRADO', titulo: 'Entregado', tono: 'quieto' },
  { id: 'CANCELADO', titulo: 'Cancelado', tono: 'fuera' },
]

/**
 * One step of the board, as the backend allows it (S2). Forward: Pendiente → En preparación prints the
 * comanda the first time ('imprimir') and afterwards only moves it ('preparar'), En preparación → Para
 * retirar marks it ready ('listo'), Para retirar → Entregado hands it over ('retirado'). Back
 * ('volver'): Para retirar → En preparación → Pendiente.
 */
export type Movimiento = 'imprimir' | 'preparar' | 'listo' | 'retirado' | 'volver'

/** The columns a card walks through, left to right; Cancelado is reached only by its own button. */
const CAMINO: readonly ColumnaTablero[] = ['TOMADO', 'EN_PREPARACION', 'PARA_RETIRAR', 'RETIRADO']

/**
 * What dropping a card of `origen` on `destino` does (S8, L8): the one-step moves to chain, in order,
 * or null when that move is not allowed. Any column forward or back, e.g. En preparación → Entregado =
 * listo, retirado; a Pendiente never printed (`impreso` false) prints first. Never out of Entregado or
 * Cancelado, and never onto Cancelado (cancelling keeps its confirmation button).
 */
export function planMovimiento(origen: ColumnaTablero, destino: ColumnaTablero, impreso = false): Movimiento[] | null {
  if (origen === 'RETIRADO' || origen === 'CANCELADO' || destino === 'CANCELADO') return null
  const desde = CAMINO.indexOf(origen)
  const hasta = CAMINO.indexOf(destino)
  if (desde === hasta) return null
  if (hasta < desde) return Array.from({ length: desde - hasta }, () => 'volver' as const)
  return CAMINO.slice(desde, hasta).map((columna): Movimiento => {
    if (columna === 'TOMADO') return impreso ? 'preparar' : 'imprimir'
    return columna === 'EN_PREPARACION' ? 'listo' : 'retirado'
  })
}

/** The state one step back (mirrors the backend's /volver), or null when the order cannot go back. */
export function estadoAnterior(estado: EstadoPedido): EstadoPedido | null {
  switch (estado) {
    case 'PARA_RETIRAR':
    case 'EN_CAMINO':
      return 'EN_PREPARACION'
    case 'EN_PREPARACION':
      return 'TOMADO'
    default:
      return null
  }
}

/** EN_CAMINO exists in the model but nothing moves there yet (S4): it would still be in preparation. */
export function columnaDe(estado: EstadoPedido): ColumnaTablero {
  return estado === 'EN_CAMINO' ? 'EN_PREPARACION' : estado
}

/**
 * The orders of each column, keeping the backend's order (inside each state, by when it is due), so
 * each column reads top-down by how soon it goes out. Cancelled ones only when asked for.
 */
export function repartir(
  pedidos: readonly PedidoVista[],
  conCancelados: boolean,
): { id: ColumnaTablero; titulo: string; tono: TonoColumna; pedidos: PedidoVista[] }[] {
  return COLUMNAS.filter((c) => conCancelados || c.id !== 'CANCELADO').map((c) => ({
    ...c,
    pedidos: pedidos.filter((p) => columnaDe(p.estado) === c.id),
  }))
}

/** KPI tiles over the board, computed from tonight's list. Amounts in centavos. */
export type ResumenNoche = {
  /** Not picked up and not cancelled. */
  abiertos: number
  /** Sum of the totals of every order not cancelled. */
  vendido: number
  /** Sum of the totals not paid yet, cancelled excluded. */
  porCobrar: number
}

export function resumenNoche(pedidos: readonly PedidoVista[]): ResumenNoche {
  const vigentes = pedidos.filter((p) => p.estado !== 'CANCELADO')
  return {
    abiertos: vigentes.filter((p) => p.estado !== 'RETIRADO').length,
    vendido: vigentes.reduce((suma, p) => suma + p.total, 0),
    porCobrar: vigentes.filter((p) => p.pago === 'SIN_PAGAR').reduce((suma, p) => suma + p.total, 0),
  }
}

/** One short line of the card: "3× Carne · horno" (oven count circled on screen) or "2× JyQ · frita". */
export type RenglonCorto = { clave: string; cantidad: number; gusto: string; nombre: string; horno: boolean }

export function renglonesCortos(lineas: readonly PedidoLineaVista[]): RenglonCorto[] {
  return lineas.flatMap((l) => [
    ...(l.horno > 0
      ? [{ clave: `${l.productoId}h`, cantidad: l.horno, gusto: l.nombreCorto, nombre: l.nombre, horno: true }]
      : []),
    ...(l.frita > 0
      ? [{ clave: `${l.productoId}f`, cantidad: l.frita, gusto: l.nombreCorto, nombre: l.nombre, horno: false }]
      : []),
  ])
}
