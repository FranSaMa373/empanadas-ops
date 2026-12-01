import type { Usuario } from './usuariosApi'

/** The password rule (S3) as one line, the same everywhere a new password is typed. */
export const REGLA_CONTRASENIA = 'Mínimo 10 caracteres, 3 números, sin espacios'

export type PistaRegla = { texto: string; cumple: boolean }

/**
 * Live hints for a password being typed. Only a guide: the backend's Contrasenia decides (and its
 * 400 message is what the form shows), so nothing here blocks sending.
 */
export function pistasContrasenia(valor: string): PistaRegla[] {
  const numeros = (valor.match(/[0-9]/g) ?? []).length
  return [
    { texto: '10 caracteres', cumple: valor.length >= 10 },
    { texto: '3 números', cumple: numeros >= 3 },
    { texto: 'Sin espacios', cumple: valor.length > 0 && !/\s/.test(valor) },
  ]
}

export const ERROR_REPETIR = 'Las dos contraseñas no coinciden.'

function dueniosActivos(lista: Usuario[]): number {
  return lista.filter((u) => u.activo && u.rol === 'DUENIO').length
}

/** The one active owner left: the backend refuses to deactivate or demote it. */
function esUltimoDuenio(usuario: Usuario, lista: Usuario[]): boolean {
  return usuario.activo && usuario.rol === 'DUENIO' && dueniosActivos(lista) <= 1
}

/**
 * Why the backend would refuse to deactivate this user (the row action is aria-disabled with this
 * as its tooltip), or null. The server still decides: a 409 is shown as it comes.
 */
export function motivoNoDesactivar(usuario: Usuario, lista: Usuario[], yo: number): string | null {
  if (usuario.id === yo) return 'No podés desactivarte a vos mismo'
  if (esUltimoDuenio(usuario, lista)) return 'Tiene que quedar al menos un dueño activo'
  return null
}

/** Why the role cannot change (the last active owner cannot become an employee), or null. */
export function motivoNoCambiarRol(usuario: Usuario, lista: Usuario[]): string | null {
  if (esUltimoDuenio(usuario, lista)) return 'Es el único dueño activo: no puede pasar a empleado'
  return null
}
