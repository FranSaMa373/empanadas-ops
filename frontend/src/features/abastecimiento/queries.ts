import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  anularCompra,
  corregirCompra,
  crearInsumo,
  getCompra,
  listarCompras,
  listarInsumos,
  registrarCompra,
  TAMANIO_PAGINA,
  type FiltrosCompras,
} from './abastecimientoApi'

const COMPRAS = ['abastecimiento', 'compras'] as const

/**
 * Query keys: the "name" of each piece of cached server data.
 * Invalidating a key marks it stale, so every screen showing it refetches.
 */
export const claves = {
  insumos: ['abastecimiento', 'insumos'] as const,
  /** Prefix of every purchases key: invalidating it refreshes lists and details. */
  compras: COMPRAS,
  /** One page of the list: filters, page and size are part of the key. */
  paginaCompras: (filtros: FiltrosCompras, pagina: number, tamanio: number) =>
    [...COMPRAS, 'lista', { ...filtros, pagina, tamanio }] as const,
  compra: (id: number) => [...COMPRAS, 'detalle', id] as const,
}

export function useInsumos() {
  return useQuery({ queryKey: claves.insumos, queryFn: listarInsumos })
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
 * Registering or voiding a purchase changes the purchase list AND the
 * supplies' current cost (the backend recalculates it), so both are invalidated.
 */
function useInvalidarAbastecimiento() {
  const queryClient = useQueryClient()
  return () =>
    Promise.all([
      queryClient.invalidateQueries({ queryKey: claves.compras }),
      queryClient.invalidateQueries({ queryKey: claves.insumos }),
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
