import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { mensajeDeError } from '../../../shared/lib/errores'
import { imprimirComanda } from '../impresion/impresora'
import { getComanda } from '../pedidosApi'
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
import type { ColumnaTablero, Movimiento } from './tableroVista'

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

/**
 * A chain of moves stopped at one step: the message is that step's (the backend's), `alcanzado` is
 * the order as the last step that went through left it (none when the first step failed).
 */
export class MovimientoCortado extends Error {
  readonly alcanzado: PedidoVista | undefined

  constructor(causa: unknown, alcanzado: PedidoVista | undefined) {
    super(mensajeDeError(causa))
    this.name = 'MovimientoCortado'
    this.alcanzado = alcanzado
  }
}

/**
 * The 'imprimir' step of a longer move: the same path as the card's "Imprimir" (fetch the comanda,
 * print it, mark it printed), awaited. The chain goes on only once the server has the order in
 * preparation; otherwise it stops here and says why.
 */
async function imprimirYPreparar(id: number): Promise<PedidoVista> {
  const resultado = await imprimirComanda(await getComanda(id))
  if (resultado.rechazo) throw new Error(resultado.rechazo)
  const pedido = resultado.pedido as PedidoVista
  if (resultado.sinConfirmar || pedido.estado !== 'EN_PREPARACION') {
    throw new Error(
      `La comanda N° ${pedido.numero} salió impresa, pero el pedido todavía no pasó a En preparación; no se movió más.`,
    )
  }
  return pedido
}

function dar(id: number, paso: Movimiento): Promise<PedidoVista> {
  return paso === 'imprimir' ? imprimirYPreparar(id) : ejecutar(id, { tipo: paso })
}

/**
 * A card dropped on another column of the board (S8, L8): the existing one-step calls, one after the
 * other, each awaited. The card shows in `destino` at once (optimistic). If a step fails (409, network,
 * printing), the chain stops, the card shows where the last step that went through left it, the
 * error is shown and the list is refetched, so it ends where the server says.
 */
export function useMoverPedido() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async ({ id, pasos }: { id: number; pasos: readonly Movimiento[]; destino: ColumnaTablero }) => {
      let alcanzado: PedidoVista | undefined
      for (const paso of pasos) {
        try {
          alcanzado = await dar(id, paso)
        } catch (error) {
          throw new MovimientoCortado(error, alcanzado)
        }
      }
      if (!alcanzado) throw new Error('No hay nada que mover.')
      return alcanzado
    },
    onMutate: async ({ id, destino }) => {
      await queryClient.cancelQueries({ queryKey: clavesComandas.noche })
      const antes = queryClient.getQueryData<PedidoVista[]>(clavesComandas.noche)
      const estado: EstadoPedido = destino
      queryClient.setQueryData<PedidoVista[]>(clavesComandas.noche, (lista) =>
        lista?.map((p) => (p.id === id ? { ...p, estado } : p)),
      )
      return { antes }
    },
    onError: (error, _variables, contexto) => {
      const alcanzado = error instanceof MovimientoCortado ? error.alcanzado : undefined
      if (alcanzado) {
        queryClient.setQueryData<PedidoVista[]>(clavesComandas.noche, (lista) =>
          lista?.map((p) => (p.id === alcanzado.id ? alcanzado : p)),
        )
      } else if (contexto?.antes) {
        queryClient.setQueryData(clavesComandas.noche, contexto.antes)
      }
    },
    onSuccess: (pedido) => {
      queryClient.setQueryData<PedidoVista[]>(clavesComandas.noche, (lista) =>
        lista?.map((p) => (p.id === pedido.id ? pedido : p)),
      )
    },
    onSettled: () => queryClient.invalidateQueries({ queryKey: PEDIDOS }),
  })
}
