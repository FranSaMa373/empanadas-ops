import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  anularCobro,
  cancelarPedido,
  cobrarPedido,
  listarPedidosDeLaNoche,
  marcarListo,
  marcarRetirado,
  prepararPedido,
  volverPedido,
  type EstadoPedido,
  type MedioPago,
  type PedidoVista,
} from './comandasApi'
import { estadoAnterior } from './tableroVista'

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
  | { tipo: 'volver' }
  | { tipo: 'preparar' }
  | { tipo: 'cobrar'; medio: MedioPago }
  | { tipo: 'anular-cobro' }
  | { tipo: 'cancelar' }

function ejecutar(id: number, accion: AccionPedido): Promise<PedidoVista> {
  switch (accion.tipo) {
    case 'listo':
      return marcarListo(id)
    case 'retirado':
      return marcarRetirado(id)
    case 'volver':
      return volverPedido(id)
    case 'preparar':
      return prepararPedido(id)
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

/** A board move done by the backend (printing goes through the print queue instead). */
export type TipoMovimiento = 'listo' | 'retirado' | 'volver' | 'preparar'

/** The state a move leaves the order in, for the optimistic update; null when it would not move. */
function estadoTras(tipo: TipoMovimiento, estado: EstadoPedido): EstadoPedido | null {
  switch (tipo) {
    case 'listo':
      return 'PARA_RETIRAR'
    case 'retirado':
      return 'RETIRADO'
    case 'preparar':
      return 'EN_PREPARACION'
    case 'volver':
      return estadoAnterior(estado)
  }
}

/**
 * A card dropped on the next or previous column of the board. The card moves at once (optimistic); if the
 * backend refuses (409, network), the list goes back to what it was and the error is shown.
 */
export function useMoverPedido() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, tipo }: { id: number; tipo: TipoMovimiento }) => ejecutar(id, { tipo }),
    onMutate: async ({ id, tipo }) => {
      await queryClient.cancelQueries({ queryKey: clavesComandas.noche })
      const antes = queryClient.getQueryData<PedidoVista[]>(clavesComandas.noche)
      queryClient.setQueryData<PedidoVista[]>(clavesComandas.noche, (lista) =>
        lista?.map((p) => {
          const estado = p.id === id ? estadoTras(tipo, p.estado) : null
          return estado ? { ...p, estado } : p
        }),
      )
      return { antes }
    },
    onError: (_error, _variables, contexto) => {
      if (contexto?.antes) queryClient.setQueryData(clavesComandas.noche, contexto.antes)
    },
    onSuccess: (pedido) => {
      queryClient.setQueryData<PedidoVista[]>(clavesComandas.noche, (lista) =>
        lista?.map((p) => (p.id === pedido.id ? pedido : p)),
      )
    },
    onSettled: () => queryClient.invalidateQueries({ queryKey: PEDIDOS }),
  })
}
