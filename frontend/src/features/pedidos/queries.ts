import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  actualizarConfiguracionPedidos,
  anularCobro,
  cancelarPedido,
  cerrarCaja,
  cobrarPedido,
  cotizarPedido,
  crearPedido,
  getCierreCaja,
  getColaImpresion,
  getComanda,
  getConfiguracionPedidos,
  getDatosToma,
  getPedido,
  listarPedidosDeLaNoche,
  marcarImpreso,
  marcarListo,
  marcarRetirado,
  type CerrarCaja,
  type CotizarPedido,
  type CrearPedido,
  type DiaJornada,
  type MedioPago,
} from './pedidosApi'
import { useRefrescoPedidos } from './enVivo/tableroEnVivo'

const PEDIDOS = ['pedidos'] as const

/** Query keys of the orders. Any change invalidates the whole prefix: tonight's orders are a short list. */
export const clavesPedidos = {
  todos: PEDIDOS,
  toma: [...PEDIDOS, 'toma'] as const,
  cotizacion: (pedido: CotizarPedido) => [...PEDIDOS, 'cotizacion', pedido] as const,
  noche: [...PEDIDOS, 'noche'] as const,
  detalle: (id: number) => [...PEDIDOS, 'detalle', id] as const,
  comanda: (id: number) => [...PEDIDOS, 'comanda', id] as const,
  cola: [...PEDIDOS, 'cola-impresion'] as const,
  configuracion: [...PEDIDOS, 'configuracion'] as const,
  cierre: (fecha?: string) => [...PEDIDOS, 'cierre', fecha ?? 'hoy'] as const,
}

/**
 * The order screen's data. Refreshed every 30 s: the clock ("Hora:"), the slots that are still
 * ahead and the stock move while the screen stays open all night.
 */
export function useDatosToma() {
  return useQuery({ queryKey: clavesPedidos.toma, queryFn: getDatosToma, refetchInterval: 30_000, staleTime: 0 })
}

/**
 * Live price. `pedido` null (no empanadas yet) never asks. The previous price stays on screen
 * while the next one loads, so the total does not blink at every tap.
 */
export function useCotizacionPedido(pedido: CotizarPedido | null) {
  return useQuery({
    queryKey: clavesPedidos.cotizacion(pedido ?? { lineas: [] }),
    queryFn: () => cotizarPedido(pedido as CotizarPedido),
    enabled: pedido !== null,
    placeholderData: keepPreviousData,
    staleTime: 60_000,
  })
}

/** @param refetchInterval ms; the Pedidos screen polls so a second counter sees the changes */
export function usePedidosDeLaNoche(refetchInterval: number | false = false) {
  return useQuery({ queryKey: clavesPedidos.noche, queryFn: listarPedidosDeLaNoche, refetchInterval, staleTime: 0 })
}

/** `id` NaN (a bad URL) never asks the API. */
export function usePedido(id: number) {
  return useQuery({ queryKey: clavesPedidos.detalle(id), queryFn: () => getPedido(id), enabled: Number.isInteger(id) && id > 0 })
}

export function useComanda(id: number) {
  return useQuery({ queryKey: clavesPedidos.comanda(id), queryFn: () => getComanda(id), enabled: Number.isInteger(id) && id > 0 })
}

/**
 * The print queue, polled (S6); slower while the live stream is up, which refetches it on every
 * change (S2). Used by useColaImpresion; prefer that hook, it also prints.
 */
export function useColaImpresionQuery(activa = true, cadaMs = 5_000) {
  const refetchInterval = useRefrescoPedidos(cadaMs)
  return useQuery({
    queryKey: clavesPedidos.cola,
    queryFn: getColaImpresion,
    enabled: activa,
    refetchInterval: activa ? refetchInterval : false,
    refetchIntervalInBackground: true,
    staleTime: 0,
  })
}

export function useConfiguracionPedidos() {
  return useQuery({ queryKey: clavesPedidos.configuracion, queryFn: getConfiguracionPedidos })
}

/** @param fecha "yyyy-MM-dd"; omitted = today */
export function useCierreCaja(fecha?: string) {
  return useQuery({ queryKey: clavesPedidos.cierre(fecha), queryFn: () => getCierreCaja(fecha), staleTime: 0 })
}

/**
 * Every mutation refreshes the orders; printing and cancelling also move stock, so the stock and
 * product screens ask again too. A 409 refreshes as well: another counter changed the order.
 */
function useInvalidar() {
  const queryClient = useQueryClient()
  return () =>
    Promise.all([
      queryClient.invalidateQueries({ queryKey: PEDIDOS }),
      queryClient.invalidateQueries({ queryKey: ['stock'] }),
      queryClient.invalidateQueries({ queryKey: ['productos'] }),
    ])
}

export function useCrearPedido() {
  const invalidar = useInvalidar()
  return useMutation({ mutationFn: (pedido: CrearPedido) => crearPedido(pedido), onSuccess: invalidar, onError: invalidar })
}

export function useMarcarImpreso() {
  const invalidar = useInvalidar()
  return useMutation({ mutationFn: marcarImpreso, onSuccess: invalidar, onError: invalidar })
}

export function useMarcarListo() {
  const invalidar = useInvalidar()
  return useMutation({ mutationFn: marcarListo, onSuccess: invalidar, onError: invalidar })
}

export function useMarcarRetirado() {
  const invalidar = useInvalidar()
  return useMutation({ mutationFn: marcarRetirado, onSuccess: invalidar, onError: invalidar })
}

export function useCobrarPedido() {
  const invalidar = useInvalidar()
  return useMutation({
    mutationFn: ({ id, medio }: { id: number; medio: MedioPago }) => cobrarPedido(id, medio),
    onSuccess: invalidar,
    onError: invalidar,
  })
}

export function useAnularCobro() {
  const invalidar = useInvalidar()
  return useMutation({ mutationFn: anularCobro, onSuccess: invalidar, onError: invalidar })
}

export function useCancelarPedido() {
  const invalidar = useInvalidar()
  return useMutation({ mutationFn: cancelarPedido, onSuccess: invalidar, onError: invalidar })
}

export function useActualizarConfiguracionPedidos() {
  const invalidar = useInvalidar()
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (dias: DiaJornada[]) => actualizarConfiguracionPedidos(dias),
    onSuccess: () => {
      void invalidar()
      // Equilibrio divides by the days open, which now come from this week (S15).
      void queryClient.invalidateQueries({ queryKey: ['finanzas'] })
    },
    onError: invalidar,
  })
}

export function useCerrarCaja() {
  const invalidar = useInvalidar()
  return useMutation({ mutationFn: (cierre: CerrarCaja) => cerrarCaja(cierre), onSuccess: invalidar, onError: invalidar })
}
