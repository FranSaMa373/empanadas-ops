import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  actualizarCostoFijo,
  actualizarDiasAbiertos,
  agregarMonto,
  crearCostoFijo,
  desactivarCostoFijo,
  getConfiguracionFinanzas,
  getCostoFijo,
  getEquilibrio,
  getResumen,
  listarCostosFijos,
  reactivarCostoFijo,
  type ActualizarCostoFijo,
  type AgregarMonto,
  type CrearCostoFijo,
} from './finanzasApi'

const FINANZAS = ['finanzas'] as const

/** Query keys of the fixed costs. Any change invalidates the whole prefix: a few small reads. */
export const clavesFinanzas = {
  todos: FINANZAS,
  costos: [...FINANZAS, 'costos-fijos'] as const,
  costo: (id: number) => [...FINANZAS, 'costo-fijo', id] as const,
  resumen: [...FINANZAS, 'resumen'] as const,
  equilibrio: [...FINANZAS, 'equilibrio'] as const,
  configuracion: [...FINANZAS, 'configuracion'] as const,
}

export function useCostosFijos() {
  return useQuery({ queryKey: clavesFinanzas.costos, queryFn: listarCostosFijos })
}

/** `id` NaN (a bad URL) never asks the API. */
export function useCostoFijo(id: number) {
  return useQuery({
    queryKey: clavesFinanzas.costo(id),
    queryFn: () => getCostoFijo(id),
    enabled: Number.isInteger(id) && id > 0,
  })
}

export function useResumen() {
  return useQuery({ queryKey: clavesFinanzas.resumen, queryFn: getResumen })
}

export function useEquilibrio() {
  // Margins come from the catalog and recipe costs, which change on other screens: always ask again.
  return useQuery({ queryKey: clavesFinanzas.equilibrio, queryFn: getEquilibrio, staleTime: 0 })
}

export function useConfiguracionFinanzas() {
  return useQuery({ queryKey: clavesFinanzas.configuracion, queryFn: getConfiguracionFinanzas })
}

/** Every mutation refreshes the whole prefix; a 409 (stale version, repeated date) too, so a retry starts fresh. */
function useInvalidar() {
  const queryClient = useQueryClient()
  return () => queryClient.invalidateQueries({ queryKey: FINANZAS })
}

export function useCrearCostoFijo() {
  const invalidar = useInvalidar()
  return useMutation({ mutationFn: (costo: CrearCostoFijo) => crearCostoFijo(costo), onSuccess: invalidar, onError: invalidar })
}

export function useActualizarCostoFijo(id: number) {
  const invalidar = useInvalidar()
  return useMutation({
    mutationFn: (costo: ActualizarCostoFijo) => actualizarCostoFijo(id, costo),
    onSuccess: invalidar,
    onError: invalidar,
  })
}

export function useAgregarMonto(id: number) {
  const invalidar = useInvalidar()
  return useMutation({ mutationFn: (monto: AgregarMonto) => agregarMonto(id, monto), onSuccess: invalidar, onError: invalidar })
}

export function useDesactivarCostoFijo() {
  const invalidar = useInvalidar()
  return useMutation({ mutationFn: desactivarCostoFijo, onSuccess: invalidar, onError: invalidar })
}

export function useReactivarCostoFijo() {
  const invalidar = useInvalidar()
  return useMutation({ mutationFn: reactivarCostoFijo, onSuccess: invalidar, onError: invalidar })
}

export function useActualizarDiasAbiertos() {
  const invalidar = useInvalidar()
  return useMutation({ mutationFn: actualizarDiasAbiertos, onSuccess: invalidar, onError: invalidar })
}
