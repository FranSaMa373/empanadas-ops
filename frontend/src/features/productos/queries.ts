import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  crearProducto,
  definirReceta,
  desactivarProducto,
  getOrdenComanda,
  getProducto,
  listarProductos,
  ordenarComanda,
  quitarReceta,
  reactivarProducto,
  renombrarProducto,
  TAMANIO_PAGINA,
  type DefinirReceta,
  type FiltrosProductos,
  type ProductoDetalle,
  type RenombrarProducto,
} from './productosApi'
import { clavesStock } from '../stock/queries'

const PRODUCTOS = ['productos'] as const

/** Query keys of the products feature (see abastecimiento/queries.ts for the idea). */
export const clavesProductos = {
  /** Prefix of every products key: invalidating it refreshes lists and details. */
  todos: PRODUCTOS,
  pagina: (filtros: FiltrosProductos, pagina: number, tamanio: number) =>
    [...PRODUCTOS, 'lista', { ...filtros, pagina, tamanio }] as const,
  detalle: (id: number) => [...PRODUCTOS, 'detalle', id] as const,
  ordenComanda: [...PRODUCTOS, 'orden-comanda'] as const,
}

/** One page of products; the current page stays on screen while the next one loads. */
export function useProductos(filtros: FiltrosProductos, pagina: number, tamanio = TAMANIO_PAGINA) {
  return useQuery({
    queryKey: clavesProductos.pagina(filtros, pagina, tamanio),
    queryFn: () => listarProductos(filtros, pagina, tamanio),
    placeholderData: keepPreviousData,
    // The cost is computed on read from supply prices that change elsewhere (a purchase):
    // never trust the cached copy, ask again every time the screen opens.
    staleTime: 0,
  })
}

/** A product with its recipe; `id` NaN (a bad URL) never asks the API. */
export function useProducto(id: number) {
  return useQuery({
    queryKey: clavesProductos.detalle(id),
    queryFn: () => getProducto(id),
    staleTime: 0,
    enabled: Number.isInteger(id) && id > 0,
  })
}

/** The active products in the comanda's order; asked again every time the dialog opens. */
export function useOrdenComanda() {
  return useQuery({ queryKey: clavesProductos.ordenComanda, queryFn: getOrdenComanda, staleTime: 0 })
}

/** Saves the comanda order; every products key is refreshed (each row and detail carries its position). */
export function useOrdenarComanda() {
  const { invalidarTodo } = useAlGuardar()
  return useMutation({ mutationFn: ordenarComanda, onSuccess: invalidarTodo, onError: invalidarTodo })
}

/**
 * After a change: the answer is the fresh detail (store it as is), and every list
 * is refetched because the name, status or cost shown in its row may have changed.
 */
function useAlGuardar() {
  const queryClient = useQueryClient()
  return {
    guardado: (detalle: ProductoDetalle) => {
      queryClient.setQueryData(clavesProductos.detalle(detalle.id), detalle)
      return queryClient.invalidateQueries({ queryKey: [...PRODUCTOS, 'lista'] })
    },
    invalidarTodo: () => queryClient.invalidateQueries({ queryKey: PRODUCTOS }),
  }
}

export function useCrearProducto() {
  const { guardado } = useAlGuardar()
  return useMutation({ mutationFn: crearProducto, onSuccess: guardado })
}

export function useRenombrarProducto(id: number) {
  const queryClient = useQueryClient()
  const { guardado, invalidarTodo } = useAlGuardar()
  return useMutation({
    mutationFn: (cambios: RenombrarProducto) => renombrarProducto(id, cambios),
    // The product's movements show its current name.
    onSuccess: (detalle) =>
      Promise.all([guardado(detalle), queryClient.invalidateQueries({ queryKey: clavesStock.movimientos('PRODUCTO') })]),
    // A 409 may mean the version was stale: refetch so the next try sends the current one.
    onError: invalidarTodo,
  })
}

export function useDesactivarProducto() {
  const { invalidarTodo } = useAlGuardar()
  return useMutation({ mutationFn: desactivarProducto, onSuccess: invalidarTodo })
}

export function useReactivarProducto() {
  const { invalidarTodo } = useAlGuardar()
  return useMutation({ mutationFn: reactivarProducto, onSuccess: invalidarTodo })
}

export function useDefinirReceta(id: number) {
  const { guardado, invalidarTodo } = useAlGuardar()
  return useMutation({
    mutationFn: (receta: DefinirReceta) => definirReceta(id, receta),
    onSuccess: guardado,
    onError: invalidarTodo,
  })
}

export function useQuitarReceta(id: number) {
  const { guardado, invalidarTodo } = useAlGuardar()
  return useMutation({
    mutationFn: (version: number) => quitarReceta(id, version),
    onSuccess: guardado,
    onError: invalidarTodo,
  })
}
