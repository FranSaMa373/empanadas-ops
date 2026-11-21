import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  anularCobro,
  cancelarPedido,
  cobrarPedido,
  listarPedidosDeLaNoche,
  marcarListo,
  marcarRetirado,
  type MedioPago,
  type PedidoVista,
} from './comandasApi'

// Every pedidos key shares this prefix, so a change here also refreshes the other order screens.
const PEDIDOS = ['pedidos'] as const
export const clavesComandas = {
  todos: PEDIDOS,
  noche: [...PEDIDOS, 'comandas', 'noche'] as const,
}

/** Refresh period of the counter screen: orders arrive from the order screen (and later the bot). */
export const REFRESCO_MS = 10_000

export function usePedidosDeLaNoche() {
  return useQuery({
    queryKey: clavesComandas.noche,
    queryFn: listarPedidosDeLaNoche,
    staleTime: 0,
    refetchInterval: REFRESCO_MS,
  })
}

export type AccionPedido =
  | { tipo: 'listo' }
  | { tipo: 'retirado' }
  | { tipo: 'cobrar'; medio: MedioPago }
  | { tipo: 'anular-cobro' }
  | { tipo: 'cancelar' }

function ejecutar(id: number, accion: AccionPedido): Promise<PedidoVista> {
  switch (accion.tipo) {
    case 'listo':
      return marcarListo(id)
    case 'retirado':
      return marcarRetirado(id)
    case 'cobrar':
      return cobrarPedido(id, accion.medio)
    case 'anular-cobro':
      return anularCobro(id)
    case 'cancelar':
      return cancelarPedido(id)
  }
}

/**
 * One card's transitions. The answer replaces that order in the list at once; then everything under
 * `pedidos` is refetched (also after a 409, so the card shows what really happened).
 */
export function useAccionPedido(id: number) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (accion: AccionPedido) => ejecutar(id, accion),
    onSuccess: (pedido) => {
      queryClient.setQueryData<PedidoVista[]>(clavesComandas.noche, (lista) =>
        lista?.map((p) => (p.id === pedido.id ? pedido : p)),
      )
    },
    onSettled: () => queryClient.invalidateQueries({ queryKey: PEDIDOS }),
  })
}
