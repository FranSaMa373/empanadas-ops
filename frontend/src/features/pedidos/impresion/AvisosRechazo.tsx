import { Alert } from '../../../shared/ui/Alert'
import { Button } from '../../../shared/ui/Button'

/**
 * The comandas that came out on paper for an order that was no longer printable (cancelled or gone
 * meanwhile): one line each, until the person dismisses them.
 */
export function AvisosRechazo({ rechazos, onDescartar }: { rechazos: string[]; onDescartar: () => void }) {
  if (rechazos.length === 0) return null
  return (
    <Alert>
      <ul className="space-y-1">
        {rechazos.map((texto, i) => (
          <li key={i}>{texto}</li>
        ))}
      </ul>
      <Button variant="secondary" className="mt-2" onClick={onDescartar}>
        Entendido
      </Button>
    </Alert>
  )
}
