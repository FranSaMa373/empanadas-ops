import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  actualizarInsumo,
  anularCompra,
  corregirCompra,
  crearInsumo,
  desactivarInsumo,
  getCompra,
  listarCompras,
  listarInsumos,
  reactivarInsumo,
  registrarCompra,
  TAMANIO_PAGINA,
  type CambiosInsumo,
  type EstadoInsumos,
  type FiltrosCompras,
} from './abastecimientoApi'
import { clavesStock } from '../stock/queries'

const COMPRAS = ['abastecimiento', 'compras'] as const

/**
 * Query keys: the "name" of each piece of cached server data.
 * Invalidating a key marks it stale, so every screen showing it refetches.
 */
export const claves = {
  /** Prefix of every supplies key: invalidating it refreshes every status list. */
  insumos: ['abastecimiento', 'insumos'] as const,
  listaInsumos: (estado: EstadoInsumos) => ['abastecimiento', 'insumos', estado] as const,
  /** Prefix of every purchases key: invalidating it refreshes lists and details. */
  compras: COMPRAS,
  /** One page of the list: filters, page and size are part of the key. */
  paginaCompras: (filtros: FiltrosCompras, pagina: number, tamanio: number) =>
    [...COMPRAS, 'lista', { ...filtros, pagina, tamanio }] as const,
  compra: (id: number) => [...COMPRAS, 'detalle', id] as const,
}

/** Active supplies by default: what the purchase form and Inicio need. */
export function useInsumos(estado: EstadoInsumos = 'ACTIVOS') {
  return useQuery({ queryKey: claves.listaInsumos(estado), queryFn: () => listarInsumos(estado) })
}

/**
 * One page of purchases. `keepPreviousData` keeps showing the current page
 * while the next one (or a new filter) loads, so the table never blanks out.
 */
export function useCompras(filtros: FiltrosCompras, pagina: number, tamanio = TAMANIO_PAGINA) {
  return useQuery({
    queryKey: claves.paginaCompras(filtros, pagina, tamanio),
    queryFn: () => listarCompras(filtros, pagina, tamanio),
    placeholderData: keepPreviousData,
  })
}

/** A purchase with its items; `id` NaN (a bad URL) never asks the API. */
export function useCompra(id: number) {
  return useQuery({ queryKey: claves.compra(id), queryFn: () => getCompra(id), enabled: Number.isInteger(id) && id > 0 })
}

export function useCrearInsumo() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: crearInsumo,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: claves.insumos }),
  })
}

/**
 * Registering, voiding or correcting a purchase changes the purchase list, the
 * supplies' current cost (the backend recalculates it) AND their stock (each line is a
 * movement in the same transaction), so all of them are invalidated. Renaming a supply
 * changes the name its movements show, so it goes through here too.
 */
function useInvalidarAbastecimiento() {
  const queryClient = useQueryClient()
  return () =>
    Promise.all([
      queryClient.invalidateQueries({ queryKey: claves.compras }),
      queryClient.invalidateQueries({ queryKey: claves.insumos }),
      queryClient.invalidateQueries({ queryKey: clavesStock.saldos('INSUMO') }),
      queryClient.invalidateQueries({ queryKey: clavesStock.movimientos('INSUMO') }),
    ])
}

export function useRegistrarCompra() {
  const invalidar = useInvalidarAbastecimiento()
  return useMutation({ mutationFn: registrarCompra, onSuccess: invalidar })
}

export function useAnularCompra() {
  const invalidar = useInvalidarAbastecimiento()
  return useMutation({ mutationFn: anularCompra, onSuccess: invalidar })
}

export function useCorregirCompra(id: number) {
  const invalidar = useInvalidarAbastecimiento()
  return useMutation({
    mutationFn: (compra: Parameters<typeof corregirCompra>[1]) => corregirCompra(id, compra),
    onSuccess: invalidar,
  })
}

/**
 * Editing, deactivating or reactivating a supply changes the supplies lists and
 * what purchases show (a purchase's items display the supply's current name).
 */
export function useActualizarInsumo(id: number) {
  const invalidar = useInvalidarAbastecimiento()
  return useMutation({
    mutationFn: (cambios: CambiosInsumo) => actualizarInsumo(id, cambios),
    onSuccess: invalidar,
    // A 409 may mean the version was stale: refetch so the next try sends the current one.
    onError: invalidar,
  })
}

export function useDesactivarInsumo() {
  const invalidar = useInvalidarAbastecimiento()
  return useMutation({ mutationFn: desactivarInsumo, onSuccess: invalidar })
}

export function useReactivarInsumo() {
  const invalidar = useInvalidarAbastecimiento()
  return useMutation({ mutationFn: reactivarInsumo, onSuccess: invalidar })
}
