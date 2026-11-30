/**
 * Idempotency-Key per submission (S18): "si una persona apreta 15 veces el boton de guardar compra
 * igualmente se deberia mandar una unica compra". The backend runs a command once per key and answers
 * a repeated key with the first result.
 *
 * A submission is identified by what it sends (method, path and body). Its key is created on the
 * first send, reused while the same submission is sent again without a success in between (double
 * click, network error, no answer, an error the user retries unchanged), and forgotten after a
 * success: the next identical submission is a new one. Changing the form changes the body, so it
 * gets a new key.
 */
const clavesPendientes = new Map<string, string>()

export const ENCABEZADO_IDEMPOTENCIA = 'Idempotency-Key'

function huella(method: string, path: string, body: string | undefined): string {
  return `${method} ${path}\n${body ?? ''}`
}

/** The key for this submission: the pending one if it was already sent and did not succeed yet. */
export function claveDe(method: string, path: string, body: string | undefined): string {
  const id = huella(method, path, body)
  let clave = clavesPendientes.get(id)
  if (!clave) {
    clave = nuevoUuid()
    clavesPendientes.set(id, clave)
  }
  return clave
}

/** After a success: the same content sent again later is a new submission. */
export function olvidarClave(method: string, path: string, body: string | undefined): void {
  clavesPendientes.delete(huella(method, path, body))
}

export function nuevoUuid(): string {
  if (typeof crypto.randomUUID === 'function') return crypto.randomUUID()
  // Plain http on the local network is not a secure context: randomUUID is missing there,
  // getRandomValues is not. Version 4 UUID by hand.
  const bytes = crypto.getRandomValues(new Uint8Array(16))
  bytes[6] = (bytes[6] & 0x0f) | 0x40
  bytes[8] = (bytes[8] & 0x3f) | 0x80
  const hex = Array.from(bytes, (b) => b.toString(16).padStart(2, '0')).join('')
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`
}
