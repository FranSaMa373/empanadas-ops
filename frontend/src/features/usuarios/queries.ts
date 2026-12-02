import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { Me } from '../../api/client'
import { CLAVE_SESION } from '../../app/persistencia'
import {
  cambiarMiNombre,
  cambiarMiPassword,
  cambiarRol,
  crearUsuario,
  desactivarUsuario,
  listarUsuarios,
  ponerPassword,
  reactivarUsuario,
  renombrarUsuario,
  type CrearUsuario,
  type Rol,
  type Usuario,
} from './usuariosApi'

export const clavesUsuarios = {
  todos: ['usuarios'] as const,
}

export function useUsuarios() {
  return useQuery({ queryKey: clavesUsuarios.todos, queryFn: listarUsuarios })
}

/**
 * Every change refreshes the list; an error too, so a 409 (stale version, last owner) brings the
 * current versions and the next try starts fresh.
 */
function useInvalidar() {
  const queryClient = useQueryClient()
  return () => queryClient.invalidateQueries({ queryKey: clavesUsuarios.todos })
}

export function useCrearUsuario() {
  const invalidar = useInvalidar()
  return useMutation({ mutationFn: (u: CrearUsuario) => crearUsuario(u), onSuccess: invalidar, onError: invalidar })
}

export function useRenombrarUsuario(id: number) {
  const invalidar = useInvalidar()
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ nombre, version }: { nombre: string; version: number }) => renombrarUsuario(id, nombre, version),
    onSuccess: (u: Usuario) => {
      // Renaming yourself from the list: the shell shows the new alias too.
      const sesion = queryClient.getQueryData<Me>(CLAVE_SESION)
      if (sesion?.id === u.id) queryClient.setQueryData<Me>(CLAVE_SESION, { ...sesion, nombre: u.nombre })
      return invalidar()
    },
    onError: invalidar,
  })
}

export function useCambiarRol(id: number) {
  const invalidar = useInvalidar()
  return useMutation({
    mutationFn: ({ rol, version }: { rol: Rol; version: number }) => cambiarRol(id, rol, version),
    // Changing your own role closes this session too: the refetch answers 401 and useSesion logs out.
    onSuccess: invalidar,
    onError: invalidar,
  })
}

export function usePonerPassword(id: number) {
  const invalidar = useInvalidar()
  return useMutation({
    mutationFn: ({ password, version }: { password: string; version: number }) => ponerPassword(id, password, version),
    onSuccess: invalidar,
    onError: invalidar,
  })
}

export function useDesactivarUsuario() {
  const invalidar = useInvalidar()
  return useMutation({ mutationFn: desactivarUsuario, onSuccess: invalidar, onError: invalidar })
}

export function useReactivarUsuario() {
  const invalidar = useInvalidar()
  return useMutation({ mutationFn: reactivarUsuario, onSuccess: invalidar, onError: invalidar })
}

/** Own alias: the session's user is replaced at once, so the shell shows it (useSesion listens). */
export function useCambiarMiNombre() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: cambiarMiNombre,
    onSuccess: (me: Me) => {
      queryClient.setQueryData(CLAVE_SESION, me)
      // The owner's list shows aliases too.
      void queryClient.invalidateQueries({ queryKey: clavesUsuarios.todos })
    },
  })
}

export function useCambiarMiPassword() {
  return useMutation({ mutationFn: ({ actual, nueva }: { actual: string; nueva: string }) => cambiarMiPassword(actual, nueva) })
}
