import { apiFetch, type Me } from '../../api/client'
import type { components } from '../../api/schema'

// Types come from the backend's OpenAPI (docs/architecture.md §6.3.7).
/** A user as the owner sees it: never the password hash. */
export type Usuario = components['schemas']['UsuarioResponse']
export type Rol = Usuario['rol']
export type CrearUsuario = components['schemas']['CrearUsuarioRequest']

export const etiquetaRol: Record<Rol, string> = {
  DUENIO: 'Dueño',
  EMPLEADO: 'Empleado',
}

// Own account (any role).

/** The new alias, as the shell shows it. */
export function cambiarMiNombre(nombre: string): Promise<Me> {
  return apiFetch<Me>('/api/me/nombre', { method: 'PUT', json: { nombre } })
}

/** 204: this session stays, the others close. 400 with the S3 rule or a wrong current password. */
export function cambiarMiPassword(actual: string, nueva: string): Promise<void> {
  return apiFetch<void>('/api/me/password', { method: 'PUT', json: { actual, nueva } })
}

// Owner's user management (DUENIO only).

const BASE = '/api/usuarios'

/** Active ones first, then by alias. */
export function listarUsuarios(): Promise<Usuario[]> {
  return apiFetch<Usuario[]>(BASE)
}

/** 409 when the email is taken. */
export function crearUsuario(usuario: CrearUsuario): Promise<Usuario> {
  return apiFetch<Usuario>(BASE, { method: 'POST', idempotente: true, json: usuario })
}

/** Edits carry the version they saw: 409 when someone else changed the user meanwhile. */
export function renombrarUsuario(id: number, nombre: string, version: number): Promise<Usuario> {
  return apiFetch<Usuario>(`${BASE}/${id}/nombre`, { method: 'PUT', json: { nombre, version } })
}

/** Closes that user's sessions when the role changes; 409 when no active owner would be left. */
export function cambiarRol(id: number, rol: Rol, version: number): Promise<Usuario> {
  return apiFetch<Usuario>(`${BASE}/${id}/rol`, { method: 'PUT', json: { rol, version } })
}

/** Closes that user's sessions (all but this one when it is yourself). */
export function ponerPassword(id: number, password: string, version: number): Promise<Usuario> {
  return apiFetch<Usuario>(`${BASE}/${id}/password`, { method: 'PUT', json: { password, version } })
}

/** Closes that user's sessions; 409 for yourself or the last active owner. */
export function desactivarUsuario(id: number): Promise<Usuario> {
  return apiFetch<Usuario>(`${BASE}/${id}/desactivar`, { method: 'POST', idempotente: true })
}

export function reactivarUsuario(id: number): Promise<Usuario> {
  return apiFetch<Usuario>(`${BASE}/${id}/reactivar`, { method: 'POST', idempotente: true })
}
