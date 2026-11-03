import { ApiError } from '../../api/client'

/** The backend already writes human messages in ProblemDetail.detail: show them as-is. */
export function mensajeDeError(error: unknown, porDefecto = 'Ocurrió un error. Volvé a intentarlo.'): string {
  if (error instanceof ApiError) return error.problem?.detail ?? porDefecto
  if (error instanceof Error && error.message) return error.message
  return porDefecto
}
