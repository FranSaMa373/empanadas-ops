import { apiFetch } from '../../api/client'
import type { components } from '../../api/schema'

// Types come from the backend's OpenAPI: if Java changes, this stops compiling. Amounts in centavos,
// times as "HH:mm" in Argentina, dates as "yyyy-MM-dd".
/** GET /toma: server clock, pickup slots, next number and the comanda's products with today's stock. */
export type DatosToma = components['schemas']['DatosTomaPedido']
export type ProductoToma = components['schemas']['ProductoTomaPedido']
export type LineaPedido = components['schemas']['LineaPedidoRequest']
export type CrearPedido = components['schemas']['CrearPedidoRequest']
export type CotizarPedido = components['schemas']['CotizarPedidoRequest']
export type CotizacionPedido = components['schemas']['CotizacionPedido']
export type Pedido = components['schemas']['PedidoVista']
export type PedidoLinea = components['schemas']['PedidoLineaVista']
export type PedidoCombo = components['schemas']['PedidoComboVista']
/** A comanda ready to print: the order plus the full grid (every active product, 0/0 included). */
export type Comanda = components['schemas']['ComandaImpresion']
export type FilaComanda = components['schemas']['FilaComanda']
/** The week's opening hours (S15): the 7 days, each with its intervals; none = closed. */
export type Jornada = components['schemas']['JornadaVista']
export type DiaJornada = components['schemas']['DiaJornadaVista']
export type IntervaloJornada = components['schemas']['IntervaloVista']
export type DiaSemana = DiaJornada['dia']
export type CierreCaja = components['schemas']['CierreCajaVista']
export type CierreRegistrado = components['schemas']['CierreRegistrado']
export type CerrarCaja = components['schemas']['CerrarCajaRequest']
export type PedidoSinCobrar = components['schemas']['PedidoSinCobrar']
export type EstadoPedido = Pedido['estado']
export type EstadoPago = Pedido['pago']
export type MedioPago = components['schemas']['CobrarPedidoRequest']['medio']

/** Preparation states (S4). EN_CAMINO exists in the model but is not offered yet. */
export const etiquetaEstado: Record<EstadoPedido, string> = {
  TOMADO: 'Tomado',
  EN_PREPARACION: 'En preparación',
  EN_CAMINO: 'En camino',
  PARA_RETIRAR: 'Para retirar',
  RETIRADO: 'Retirado',
  CANCELADO: 'Cancelado',
}

export const etiquetaPago: Record<EstadoPago, string> = { SIN_PAGAR: 'Sin pagar', PAGADO: 'Pagado' }

export const etiquetaMedio: Record<MedioPago, string> = { MERCADO_PAGO: 'Mercado Pago', EFECTIVO: 'Efectivo' }

const BASE = '/api/pedidos'

// ---------- order screen ----------

export function getDatosToma(): Promise<DatosToma> {
  return apiFetch<DatosToma>(`${BASE}/toma`)
}

/** Live price with the automatic combos (S12); stores nothing, so it needs no idempotency key. */
export function cotizarPedido(pedido: CotizarPedido): Promise<CotizacionPedido> {
  return apiFetch<CotizacionPedido>(`${BASE}/cotizacion`, { method: 'POST', json: pedido })
}

/** A new order in TOMADO: it waits in the print queue until marked printed. */
export function crearPedido(pedido: CrearPedido): Promise<Pedido> {
  return apiFetch<Pedido>(BASE, { method: 'POST', idempotente: true, json: pedido })
}

// ---------- reading ----------

/** Tonight's orders: the active ones by when they are due, then picked up, then cancelled. */
export function listarPedidosDeLaNoche(): Promise<Pedido[]> {
  return apiFetch<Pedido[]>(BASE)
}

export function getPedido(id: number): Promise<Pedido> {
  return apiFetch<Pedido>(`${BASE}/${id}`)
}

/** Today's orders still to print (TOMADO), oldest first, each with its grid (S6). */
export function getColaImpresion(): Promise<Comanda[]> {
  return apiFetch<Comanda[]>(`${BASE}/cola-impresion`)
}

/** One comanda, to print it or reprint it. */
export function getComanda(id: number): Promise<Comanda> {
  return apiFetch<Comanda>(`${BASE}/${id}/comanda`)
}

// ---------- states (409 when the transition is not allowed from the current state) ----------

/** TOMADO → EN_PREPARACION; its empanadas leave stock once. Repeating it returns the saved warnings. */
export function marcarImpreso(id: number): Promise<Pedido> {
  return apiFetch<Pedido>(`${BASE}/${id}/impreso`, { method: 'POST', idempotente: true })
}

/** EN_PREPARACION → PARA_RETIRAR. */
export function marcarListo(id: number): Promise<Pedido> {
  return apiFetch<Pedido>(`${BASE}/${id}/listo`, { method: 'POST', idempotente: true })
}

/** Only from PARA_RETIRAR ("primero Para retirar, después Retirado", S13); from EN_PREPARACION it is 409. */
export function marcarRetirado(id: number): Promise<Pedido> {
  return apiFetch<Pedido>(`${BASE}/${id}/retirado`, { method: 'POST', idempotente: true })
}

/** Payment is apart from preparation; 409 once the day's cash is closed. */
export function cobrarPedido(id: number, medio: MedioPago): Promise<Pedido> {
  return apiFetch<Pedido>(`${BASE}/${id}/cobrar`, { method: 'POST', idempotente: true, json: { medio } })
}

export function anularCobro(id: number): Promise<Pedido> {
  return apiFetch<Pedido>(`${BASE}/${id}/anular-cobro`, { method: 'POST', idempotente: true })
}

/** A mistake (D2): a printed order gives its empanadas back. A paid one must be un-paid first. */
export function cancelarPedido(id: number): Promise<Pedido> {
  return apiFetch<Pedido>(`${BASE}/${id}/cancelar`, { method: 'POST', idempotente: true })
}

// ---------- the week's opening hours (owner, S15) ----------

export function getConfiguracionPedidos(): Promise<Jornada> {
  return apiFetch<Jornada>(`${BASE}/configuracion`)
}

/** The whole week at once: the 7 days, each with its intervals ("HH:mm"). */
export function actualizarConfiguracionPedidos(dias: DiaJornada[]): Promise<Jornada> {
  return apiFetch<Jornada>(`${BASE}/configuracion`, { method: 'PUT', json: { dias } })
}

// ---------- cash close (owner, S7) ----------

/** @param fecha "yyyy-MM-dd"; omitted = today */
export function getCierreCaja(fecha?: string): Promise<CierreCaja> {
  const query = fecha ? `?fecha=${encodeURIComponent(fecha)}` : ''
  return apiFetch<CierreCaja>(`${BASE}/cierre${query}`)
}

/** A day closes once (409 after). */
export function cerrarCaja(cierre: CerrarCaja): Promise<CierreCaja> {
  return apiFetch<CierreCaja>(`${BASE}/cierre`, { method: 'POST', idempotente: true, json: cierre })
}
