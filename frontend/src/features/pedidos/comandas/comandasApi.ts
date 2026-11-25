import { apiFetch } from '../../../api/client'

// Hand-written while the shared pedidos client and schema.d.ts are regenerated in parallel
// (features/pedidos/pedidosApi.ts). Amounts in centavos. Each type mirrors a Java record exactly.

// mirrors EstadoPedido.java; replace with generated type at integration
export type EstadoPedido = 'TOMADO' | 'EN_PREPARACION' | 'EN_CAMINO' | 'PARA_RETIRAR' | 'RETIRADO' | 'CANCELADO'
// mirrors EstadoPago.java; replace with generated type at integration
export type EstadoPago = 'SIN_PAGAR' | 'PAGADO'
// mirrors MedioPago.java; replace with generated type at integration
export type MedioPago = 'MERCADO_PAGO' | 'EFECTIVO'
// mirrors CanalPedido.java; replace with generated type at integration
export type CanalPedido = 'MANUAL'

// mirrors PedidoComboVista.java; replace with generated type at integration
export type PedidoComboVista = {
  comboId: number
  nombre: string
  /** Empanadas in one combo. */
  cantidad: number
  /** Price of one combo. */
  precio: number
  /** How many times it was applied. */
  veces: number
}

// mirrors PedidoLineaVista.java; replace with generated type at integration
export type PedidoLineaVista = {
  productoId: number
  nombre: string
  /** What the comanda prints. */
  nombreCorto: string
  /** To the oven (circled). */
  horno: number
  frita: number
  precioUnidad: number
}

// mirrors PedidoVista.java; replace with generated type at integration
export type PedidoVista = {
  id: number
  /** The number of the day: "N° 41". */
  numero: number
  /** Business day, "yyyy-mm-dd". */
  fecha: string
  canal: CanalPedido
  /** Pickup time "HH:mm"; null = Mostrador. */
  retiraA?: string | null
  mostrador: boolean
  /** "HH:mm" it was taken. */
  horaPedido: string
  nombre?: string | null
  telefono?: string | null
  estado: EstadoPedido
  pago: EstadoPago
  medioPago?: MedioPago | null
  usarCombos: boolean
  total: number
  totalPorUnidad: number
  /** totalPorUnidad − total. */
  ahorro: number
  combos: PedidoComboVista[]
  lineas: PedidoLineaVista[]
  cantidadEmpanadas: number
  horno: number
  fritas: number
  /** What the stock warned when it was printed; empty when nothing. */
  avisosStock: string[]
  impresoEn?: string | null
  cobradoEn?: string | null
  retiradoEn?: string | null
  canceladoEn?: string | null
  creadoEn: string
}

const BASE = '/api/pedidos'

/** Tonight's orders: active ones by when they are due, then picked up, then cancelled (sorted by the backend). */
export function listarPedidosDeLaNoche(): Promise<PedidoVista[]> {
  return apiFetch<PedidoVista[]>(BASE)
}

/** EN_PREPARACION → PARA_RETIRAR; 409 before printing or when repeated. */
export function marcarListo(id: number): Promise<PedidoVista> {
  return apiFetch<PedidoVista>(`${BASE}/${id}/listo`, { method: 'POST', idempotente: true })
}

/** One state back: Para retirar / En camino → En preparación → Pendiente; 409 from Pendiente, Entregado or Cancelado. */
export function volverPedido(id: number): Promise<PedidoVista> {
  return apiFetch<PedidoVista>(`${BASE}/${id}/volver`, { method: 'POST', idempotente: true })
}

/** An already printed order back from Pendiente to En preparación without printing; 409 if never printed. */
export function prepararPedido(id: number): Promise<PedidoVista> {
  return apiFetch<PedidoVista>(`${BASE}/${id}/preparar`, { method: 'POST', idempotente: true })
}

/** Only from PARA_RETIRAR (S13); from EN_PREPARACION it is 409 "Primero pasá el pedido N° X a Para retirar". */
export function marcarRetirado(id: number): Promise<PedidoVista> {
  return apiFetch<PedidoVista>(`${BASE}/${id}/retirado`, { method: 'POST', idempotente: true })
}

/** 409 when already paid, cancelled, or the day's cash is closed. */
export function cobrarPedido(id: number, medio: MedioPago): Promise<PedidoVista> {
  return apiFetch<PedidoVista>(`${BASE}/${id}/cobrar`, { method: 'POST', idempotente: true, json: { medio } })
}

export function anularCobro(id: number): Promise<PedidoVista> {
  return apiFetch<PedidoVista>(`${BASE}/${id}/anular-cobro`, { method: 'POST', idempotente: true })
}

/** The order's empanadas go back to stock (printed or not); 409 when paid ("primero anulá el cobro"). */
export function cancelarPedido(id: number): Promise<PedidoVista> {
  return apiFetch<PedidoVista>(`${BASE}/${id}/cancelar`, { method: 'POST', idempotente: true })
}
