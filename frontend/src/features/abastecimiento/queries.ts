import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  anularCompra,
  corregirCompra,
  crearInsumo,
  listarCompras,
  listarInsumos,
  registrarCompra,
} from './abastecimientoApi'

/**
 * Query keys: the "name" of each piece of cached server data.
 * Invalidating a key marks it stale, so every screen showing it refetches.
 */
export const claves = {
  insumos: ['abastecimiento', 'insumos'] as const,
  compras: ['abastecimiento', 'compras'] as const,
}

export function useInsumos() {
  return useQuery({ queryKey: claves.insumos, queryFn: listarInsumos })
}

export function useCompras() {
  return useQuery({ queryKey: claves.compras, queryFn: listarCompras })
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
