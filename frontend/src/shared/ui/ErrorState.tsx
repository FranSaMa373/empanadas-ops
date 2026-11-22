import { mensajeDeError } from '../lib/errores'
import { Alert } from './Alert'
import { Button } from './Button'
import { IconoReintentar } from './icons'

type Props = {
  error: unknown
  title?: string
  onRetry: () => void
}

/** A failed load: names the problem (the backend's own message) and offers the way out. */
export function ErrorState({ error, title = 'No se pudo cargar', onRetry }: Props) {
  return (
    <Alert>
      <p className="font-semibold">{title}</p>
      <p className="mt-0.5">{mensajeDeError(error)}</p>
      <Button variant="secondary" className="mt-3" onClick={onRetry}>
        <IconoReintentar className="size-4.5" />
        Reintentar
      </Button>
    </Alert>
  )
}
