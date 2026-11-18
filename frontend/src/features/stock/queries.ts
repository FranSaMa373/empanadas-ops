import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  ajustarInsumo,
  ajustarProducto,
  egresarInsumo,
  egresarProducto,
  ingresarProducto,
  listarMovimientos,
  listarSaldos,
  registrarMovimientosInsumos,
  registrarMovimientosProductos,
  TAMANIO_PAGINA,
  type Ajuste,
  type Egreso,
  type FiltrosMovimientos,
  type IngresoProducto,
  type Operacion,
  type SaldoItem,
  type TipoItem,
} from './stockApi'

const STOCK = ['stock'] as const

/** Query keys of the stock feature (see abastecimiento/queries.ts for the idea). */
export const clavesStock = {
  /** Prefix of every stock key. */
  todo: STOCK,
  /** Prefix of every balance query of one item type (all of them, or a batch of ids). */
  saldos: (tipo: TipoItem) => [...STOCK, 'saldos', tipo] as const,
  saldosDe: (tipo: TipoItem, ids: readonly number[] | undefined) =>
    [...STOCK, 'saldos', tipo, ids ? [...ids].sort((a, b) => a - b) : 'todos'] as const,
  /** Prefix of every movements page of one item type. */
  movimientos: (tipo: TipoItem) => [...STOCK, 'movimientos', tipo] as const,
  paginaMovimientos: (tipo: TipoItem, filtros: FiltrosMovimientos, pagina: number, tamanio: number) =>
    [...STOCK, 'movimientos', tipo, { ...filtros, pagina, tamanio }] as const,
}

/**
 * Item id -> balance, in the answer of `useSaldos` (every item, no ids): it only lists the items
 * that ever moved, so an absent id has 0. Answers asked by ids never need this (see useSaldosDe).
 */
export function cantidadDe(saldos: SaldoItem[] | undefined, itemId: number): number {
  return saldos?.find((s) => s.itemId === itemId)?.cantidad ?? 0
}

/**
 * The balance of every item of one type (the supplies list, "Nuevo movimiento"). Stock changes
 * from several screens (a purchase moves supplies), so it is always asked again when a screen opens.
 */
export function useSaldos(tipo: TipoItem) {
  return useQuery({
    queryKey: clavesStock.saldosDe(tipo, undefined),
    queryFn: () => listarSaldos(tipo),
    staleTime: 0,
  })
}

/**
 * The balances of a batch of items (one page of products) as id -> balance. Asked by ids, the
 * backend answers one element per id (0 for an item that never moved), so there is no fallback.
 */
export function useSaldosDe(tipo: TipoItem, ids: readonly number[]) {
  return useQuery({
    queryKey: clavesStock.saldosDe(tipo, ids),
    queryFn: () => listarSaldos(tipo, ids),
    enabled: ids.length > 0,
    select: (saldos) => new Map(saldos.map((s) => [s.itemId, s.cantidad])),
    // No placeholder: another page's balances must not be read as this page's.
    staleTime: 0,
  })
}

/** One item's balance (an edit or stock dialog); `id` that is not a valid id never asks the API. */
export function useSaldo(tipo: TipoItem, id: number) {
  const valido = Number.isInteger(id) && id > 0
  return useQuery({
    queryKey: clavesStock.saldosDe(tipo, valido ? [id] : []),
    queryFn: () => listarSaldos(tipo, [id]),
    enabled: valido,
    // One id asked, one element answered.
    select: (saldos) => saldos[0].cantidad,
    staleTime: 0,
  })
}

/** One page of the ledger, filtered and sorted by the server; the current page stays on screen while the next one loads. */
export function useMovimientos(tipo: TipoItem, filtros: FiltrosMovimientos, pagina: number, tamanio = TAMANIO_PAGINA) {
  return useQuery({
    queryKey: clavesStock.paginaMovimientos(tipo, filtros, pagina, tamanio),
    queryFn: () => listarMovimientos(tipo, filtros, pagina, tamanio),
    placeholderData: keepPreviousData,
    staleTime: 0,
  })
}

/**
 * Every stock command can touch both item types (an empanada ingress with "Usar insumos
 * actuales" also moves supplies), so balances and movements are refetched as a whole.
 * After a 409 too: the balance the person saw may be stale, and the next try needs the current one.
 */
function useInvalidarStock() {
  const queryClient = useQueryClient()
  return () => queryClient.invalidateQueries({ queryKey: clavesStock.todo })
}

export function useEgresarInsumo(id: number) {
  const invalidar = useInvalidarStock()
  return useMutation({ mutationFn: (egreso: Egreso) => egresarInsumo(id, egreso), onSuccess: invalidar, onError: invalidar })
}

export function useAjustarInsumo(id: number) {
  const invalidar = useInvalidarStock()
  return useMutation({ mutationFn: (ajuste: Ajuste) => ajustarInsumo(id, ajuste), onSuccess: invalidar, onError: invalidar })
}

export function useIngresarProducto(id: number) {
  const invalidar = useInvalidarStock()
  return useMutation({
    mutationFn: (ingreso: IngresoProducto) => ingresarProducto(id, ingreso),
    onSuccess: invalidar,
    onError: invalidar,
  })
}

export function useEgresarProducto(id: number) {
  const invalidar = useInvalidarStock()
  return useMutation({ mutationFn: (egreso: Egreso) => egresarProducto(id, egreso), onSuccess: invalidar, onError: invalidar })
}

export function useAjustarProducto(id: number) {
  const invalidar = useInvalidarStock()
  return useMutation({ mutationFn: (ajuste: Ajuste) => ajustarProducto(id, ajuste), onSuccess: invalidar, onError: invalidar })
}

/** One line of "Nuevo movimiento", the same for both tabs; `usarInsumos` only exists for empanadas. */
export type LineaNueva = {
  itemId: number
  operacion: Operacion
  /** INGRESO / EGRESO: how much; AJUSTE: the stock counted. */
  cantidad: number
  /** AJUSTE only: the stock the person saw. */
  visto?: number
  motivo?: string
  usarInsumos?: boolean
}

/** "Nuevo movimiento": several lines of one tab in one request, saved all or none. */
export function useRegistrarMovimientos(tipo: TipoItem) {
  const invalidar = useInvalidarStock()
  return useMutation({
    mutationFn: (lineas: LineaNueva[]) =>
      tipo === 'INSUMO'
        ? registrarMovimientosInsumos(
            lineas.map((l) => ({ insumoId: l.itemId, operacion: l.operacion, cantidad: l.cantidad, visto: l.visto, motivo: l.motivo })),
          )
        : registrarMovimientosProductos(
            lineas.map((l) => ({
              productoId: l.itemId,
              operacion: l.operacion,
              cantidad: l.cantidad,
              visto: l.visto,
              motivo: l.motivo,
              usarInsumos: l.usarInsumos,
            })),
          ),
    onSuccess: invalidar,
    onError: invalidar,
  })
}
