import { mensajeDeError } from '../lib/errores'
import { Alert } from './Alert'
import { Button } from './Button'
import { IconoReintentar } from './icons'

type Props = {
  error: unknown
  title?: string
  onRetry: () => void
}

/**
 * A failed load, as a quiet inline strip: names the problem (the backend's own message) and
 * offers the way out on the same line when it fits.
 */
export function ErrorState({ error, title = 'No se pudo cargar', onRetry }: Props) {
  return (
    <Alert className="items-center">
      <div className="flex flex-wrap items-center gap-x-3 gap-y-1.5">
        <p className="min-w-0">
          <span className="font-semibold">{title}.</span> {mensajeDeError(error)}
        </p>
        <Button variant="ghost" className="-my-1" onClick={onRetry}>
          <IconoReintentar className="size-4" />
          Reintentar
        </Button>
      </div>
    </Alert>
  )
}
