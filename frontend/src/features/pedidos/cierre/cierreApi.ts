import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { apiFetch } from '../../../api/client'
import type { EstadoPedido } from '../comandas/comandasApi'

// Hand-written while schema.d.ts is regenerated in parallel. Amounts in centavos.

// mirrors CantidadPorEstado.java; replace with generated type at integration
export type CantidadPorEstado = { estado: EstadoPedido; cantidad: number }

// mirrors PedidoSinCobrar.java; replace with generated type at integration
export type PedidoSinCobrar = { id: number; numero: number; nombre?: string | null; estado: EstadoPedido; total: number }

// mirrors CierreRegistrado.java; replace with generated type at integration
/** Differences = counted − expected (negative = missing). */
export type CierreRegistrado = {
  esperadoMp: number
  esperadoEfectivo: number
  contadoMp: number
  contadoEfectivo: number
  diferenciaMp: number
  diferenciaEfectivo: number
  diferenciaTotal: number
  nota?: string | null
  /** Name of who closed it. */
  cerradoPor: string
  creadoEn: string
}

// mirrors CierreCajaVista.java; replace with generated type at integration
export type CierreCajaVista = {
  /** Business day, "yyyy-mm-dd". */
  fecha: string
  esperadoMp: number
  esperadoEfectivo: number
  esperadoTotal: number
  /** Orders of the day not cancelled. */
  cantidadPedidos: number
  /** Every state, in the order of the flow, with 0 when none. */
  porEstado: CantidadPorEstado[]
  /** Not cancelled and not paid, by number. */
  sinCobrar: PedidoSinCobrar[]
  totalSinCobrar: number
  /** Null while the day is open. */
  cierre?: CierreRegistrado | null
}

// mirrors CerrarCajaRequest.java; replace with generated type at integration
export type CerrarCaja = { fecha?: string | null; contadoMp: number; contadoEfectivo: number; nota?: string | null }

const BASE = '/api/pedidos/cierre'

export function getCierreCaja(fecha: string): Promise<CierreCajaVista> {
  return apiFetch<CierreCajaVista>(`${BASE}?${new URLSearchParams({ fecha })}`)
}

/** A day closes once: 409 after. Future days 400. */
export function cerrarCaja(cierre: CerrarCaja): Promise<CierreCajaVista> {
  return apiFetch<CierreCajaVista>(BASE, { method: 'POST', idempotente: true, json: cierre })
}

const clave = (fecha: string) => ['pedidos', 'cierre', fecha] as const

/** Always asked again: payments keep arriving from the counter until the day closes. */
export function useCierreCaja(fecha: string) {
  return useQuery({ queryKey: clave(fecha), queryFn: () => getCierreCaja(fecha), staleTime: 0, enabled: fecha !== '' })
}

export function useCerrarCaja() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: cerrarCaja,
    onSuccess: (vista) => queryClient.setQueryData(clave(vista.fecha), vista),
    // A 409 (closed meanwhile, from another tab) also refreshes, so the stored close shows up.
    onSettled: () => queryClient.invalidateQueries({ queryKey: ['pedidos'] }),
  })
}
