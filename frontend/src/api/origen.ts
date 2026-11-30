/**
 * The id of this browser tab (S2, S3), sent as `X-Origen` on every change to /api/pedidos. The live
 * stream echoes it in each event (docs/arquitectura.md §6.3.6), so this tab knows which changes are
 * its own: an order taken here does not chime here.
 *
 * Kept in sessionStorage: it survives a reload of the same tab and is not shared with other tabs.
 * Letters, digits, `-` and `_`, at most 64 (what the backend accepts; anything else becomes null).
 */
export const ENCABEZADO_ORIGEN = 'X-Origen'

const CLAVE = 'empanadas-ops:origen'

let enMemoria: string | null = null

function nuevoId(): string {
  const bytes = crypto.getRandomValues(new Uint8Array(9))
  return `pestania-${Array.from(bytes, (b) => b.toString(36).padStart(2, '0')).join('')}`
}

export function idDePestania(): string {
  if (enMemoria) return enMemoria
  try {
    const guardado = sessionStorage.getItem(CLAVE)
    if (guardado && /^[A-Za-z0-9_-]{1,64}$/.test(guardado)) {
      enMemoria = guardado
      return guardado
    }
    enMemoria = nuevoId()
    sessionStorage.setItem(CLAVE, enMemoria)
  } catch {
    // No sessionStorage (private mode, blocked storage): the id lasts this page load.
    enMemoria ??= nuevoId()
  }
  return enMemoria
}

/** Changes to the orders carry the tab's id; nothing else needs it. */
export function llevaOrigen(path: string): boolean {
  return path === '/api/pedidos' || path.startsWith('/api/pedidos/') || path.startsWith('/api/pedidos?')
}
