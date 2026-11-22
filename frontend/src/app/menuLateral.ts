/** The desktop sidebar can be folded to its icons; the choice is kept in this browser. */
export const CLAVE_PLEGADA = 'menu-lateral-plegado'

export function leerPlegada(): boolean {
  try {
    return localStorage.getItem(CLAVE_PLEGADA) === '1'
  } catch {
    return false
  }
}

export function guardarPlegada(plegada: boolean) {
  try {
    localStorage.setItem(CLAVE_PLEGADA, plegada ? '1' : '0')
  } catch {
    // Private mode: the choice just lasts this visit.
  }
}

export const consultaEscritorio = '(min-width: 1024px)'
