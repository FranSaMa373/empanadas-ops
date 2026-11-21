import type { EstadoPedido, PedidoComboVista, PedidoVista } from './comandasApi'

/** Preparation state as the counter says it (S4). */
export const etiquetaEstado: Record<EstadoPedido, string> = {
  TOMADO: 'Tomado',
  EN_PREPARACION: 'En preparación',
  EN_CAMINO: 'En camino',
  PARA_RETIRAR: 'Para retirar',
  RETIRADO: 'Retirado',
  CANCELADO: 'Cancelado',
}

/** "N° 41 · María", or "N° 41" without a name. */
export function tituloPedido(pedido: Pick<PedidoVista, 'numero' | 'nombre'>): string {
  const nombre = pedido.nombre?.trim()
  return nombre ? `N° ${pedido.numero} · ${nombre}` : `N° ${pedido.numero}`
}

/** "Docena ×2 + Media docena": the combos charged. Null when none. */
export function textoCombos(combos: readonly PedidoComboVista[]): string | null {
  if (combos.length === 0) return null
  return combos.map((c) => (c.veces > 1 ? `${c.nombre} ×${c.veces}` : c.nombre)).join(' + ')
}

/** "3 al horno · 1 frita": plural only where it reads naturally. */
export function textoHornoFritas(horno: number, fritas: number): string {
  return `${horno} al horno · ${fritas} ${fritas === 1 ? 'frita' : 'fritas'}`
}
