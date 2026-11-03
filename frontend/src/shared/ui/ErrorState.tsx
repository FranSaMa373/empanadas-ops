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
    <Alert className="items-center">
      <p className="font-semibold">{title}</p>
      <p>{mensajeDeError(error)}</p>
      <Button variant="secondary" className="mt-3" onClick={onRetry}>
        <IconoReintentar />
        Reintentar
      </Button>
    </Alert>
  )
}
