import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  actualizarCombo,
  actualizarTarifa,
  asignarTarifa,
  cotizar,
  crearCombo,
  crearTarifa,
  desactivarCombo,
  desactivarTarifa,
  getMargenes,
  getTarifaDeProducto,
  listarCombos,
  listarTarifas,
  reactivarCombo,
  reactivarTarifa,
  type GuardarCombo,
  type GuardarTarifa,
} from './catalogoApi'

const CATALOGO = ['catalogo'] as const

/** Query keys of the catalog. Any change invalidates the whole prefix: it is a handful of small lists. */
export const clavesCatalogo = {
  todos: CATALOGO,
  tarifas: [...CATALOGO, 'tarifas'] as const,
  combos: [...CATALOGO, 'combos'] as const,
  margenes: [...CATALOGO, 'margenes'] as const,
  tarifaDe: (productoId: number) => [...CATALOGO, 'tarifa-de', productoId] as const,
}

export function useTarifas() {
  return useQuery({ queryKey: clavesCatalogo.tarifas, queryFn: listarTarifas })
}

export function useCombos() {
  return useQuery({ queryKey: clavesCatalogo.combos, queryFn: listarCombos })
}

export function useMargenes() {
  // Margins use recipe costs, which change with purchases made on another screen: always ask again.
  return useQuery({ queryKey: clavesCatalogo.margenes, queryFn: getMargenes, staleTime: 0 })
}

/** `productoId` NaN (a bad URL) never asks the API. */
export function useTarifaDeProducto(productoId: number) {
  return useQuery({
    queryKey: clavesCatalogo.tarifaDe(productoId),
    queryFn: () => getTarifaDeProducto(productoId),
    staleTime: 0,
    enabled: Number.isInteger(productoId) && productoId > 0,
  })
}

/** Every mutation refreshes the whole catalog; a 409 (stale version, tarifa in use) too, so a retry starts fresh. */
function useInvalidar() {
  const queryClient = useQueryClient()
  return () => queryClient.invalidateQueries({ queryKey: CATALOGO })
}

export function useCrearTarifa() {
  const invalidar = useInvalidar()
  return useMutation({ mutationFn: (tarifa: GuardarTarifa) => crearTarifa(tarifa), onSuccess: invalidar })
}

export function useActualizarTarifa(id: number) {
  const invalidar = useInvalidar()
  return useMutation({
    mutationFn: (tarifa: GuardarTarifa & { version: number }) => actualizarTarifa(id, tarifa),
    onSuccess: invalidar,
    onError: invalidar,
  })
}

export function useDesactivarTarifa() {
  const invalidar = useInvalidar()
  return useMutation({ mutationFn: desactivarTarifa, onSuccess: invalidar, onError: invalidar })
}

export function useReactivarTarifa() {
  const invalidar = useInvalidar()
  return useMutation({ mutationFn: reactivarTarifa, onSuccess: invalidar })
}

export function useAsignarTarifa() {
  const invalidar = useInvalidar()
  return useMutation({
    mutationFn: ({ productoId, tarifaId }: { productoId: number; tarifaId: number }) => asignarTarifa(productoId, tarifaId),
    onSuccess: invalidar,
    onError: invalidar,
  })
}

export function useCrearCombo() {
  const invalidar = useInvalidar()
  return useMutation({ mutationFn: (combo: GuardarCombo) => crearCombo(combo), onSuccess: invalidar })
}

export function useActualizarCombo(id: number) {
  const invalidar = useInvalidar()
  return useMutation({
    mutationFn: (combo: GuardarCombo & { version: number }) => actualizarCombo(id, combo),
    onSuccess: invalidar,
    onError: invalidar,
  })
}

export function useDesactivarCombo() {
  const invalidar = useInvalidar()
  return useMutation({ mutationFn: desactivarCombo, onSuccess: invalidar })
}

export function useReactivarCombo() {
  const invalidar = useInvalidar()
  return useMutation({ mutationFn: reactivarCombo, onSuccess: invalidar, onError: invalidar })
}

/** Not a cached query: each "Calcular" asks with what is on screen. */
export function useCotizar() {
  return useMutation({ mutationFn: cotizar })
}
