import { exigirConexion } from './conexion'
import { claveDe, ENCABEZADO_IDEMPOTENCIA, olvidarClave } from './idempotencia'
import { ENCABEZADO_ORIGEN, idDePestania, llevaOrigen } from './origen'
import type { components } from './schema'

/** Respuesta de GET /api/me, generada desde el OpenAPI del backend. */
export type Me = components['schemas']['MeResponse']

/** Respuesta de GET /api/auth/csrf. */
export type Csrf = components['schemas']['CsrfResponse']

type ProblemDetail = {
  type?: string
  title?: string
  status?: number
  detail?: string
}

export class ApiError extends Error {
  readonly status: number
  readonly problem: ProblemDetail | null

  constructor(status: number, problem: ProblemDetail | null) {
    super(problem?.detail ?? `Error ${status}`)
    this.name = 'ApiError'
    this.status = status
    this.problem = problem
  }
}

// El token CSRF vive en memoria: no hace falta que sobreviva a un refresh.
let csrf: Csrf | null = null

async function leerProblema(response: Response): Promise<ProblemDetail | null> {
  const contentType = response.headers.get('content-type') ?? ''
  if (!contentType.includes('problem+json')) return null

  try {
    return (await response.json()) as ProblemDetail
  } catch {
    return null
  }
}

export async function obtenerCsrf(): Promise<Csrf> {
  if (csrf) return csrf

  const response = await fetch('/api/auth/csrf', { credentials: 'same-origin' })
  if (!response.ok) throw new ApiError(response.status, await leerProblema(response))

  csrf = (await response.json()) as Csrf
  return csrf
}

/**
 * Se llama después de login/logout: Spring Security rota el token al cambiar
 * la autenticación (CsrfAuthenticationStrategy), así que el cacheado queda viejo.
 */
export function olvidarCsrf(): void {
  csrf = null
}

type Opciones = Omit<RequestInit, 'body'> & {
  json?: unknown
  form?: Record<string, string>
  /**
   * The endpoint creates or moves something: send an Idempotency-Key, the same one while this
   * submission is retried unchanged (see ./idempotencia).
   */
  idempotente?: boolean
  /** A key picked beforehand (a move queued offline, S5): sent as-is on every try, never forgotten here. */
  claveIdempotencia?: string
}

export async function apiFetch<T>(
  path: string,
  { json, form, headers, idempotente, claveIdempotencia, ...init }: Opciones = {},
): Promise<T> {
  // Offline nothing is sent (S4): a clear refusal instead of a fetch that fails halfway.
  exigirConexion()

  const method = (init.method ?? 'GET').toUpperCase()
  const modifica = method !== 'GET' && method !== 'HEAD'

  const finalHeaders = new Headers(headers)
  finalHeaders.set('Accept', 'application/json')

  if (modifica) {
    const { token, headerName } = await obtenerCsrf()
    finalHeaders.set(headerName, token)
    // The live stream echoes it, so this tab can tell its own changes apart (./origen). A queued
    // move brings the id of the tab that made it.
    if (llevaOrigen(path) && !finalHeaders.has(ENCABEZADO_ORIGEN)) finalHeaders.set(ENCABEZADO_ORIGEN, idDePestania())
  }

  let body: BodyInit | undefined
  if (json !== undefined) {
    finalHeaders.set('Content-Type', 'application/json')
    body = JSON.stringify(json)
  } else if (form !== undefined) {
    finalHeaders.set('Content-Type', 'application/x-www-form-urlencoded')
    body = new URLSearchParams(form)
  }

  const cuerpoJson = typeof body === 'string' ? body : undefined
  if (claveIdempotencia) finalHeaders.set(ENCABEZADO_IDEMPOTENCIA, claveIdempotencia)
  else if (idempotente) finalHeaders.set(ENCABEZADO_IDEMPOTENCIA, claveDe(method, path, cuerpoJson))

  const response = await fetch(path, {
    ...init,
    method,
    headers: finalHeaders,
    // Mismo origen: en dev lo garantiza el proxy de Vite, en prod Caddy.
    credentials: 'same-origin',
    body,
  })

  if (!response.ok) {
    throw new ApiError(response.status, await leerProblema(response))
  }
  if (idempotente) olvidarClave(method, path, cuerpoJson)

  if (response.status === 204) return undefined as T
  return (await response.json()) as T
}
