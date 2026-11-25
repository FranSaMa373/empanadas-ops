import { cn } from '../../../shared/lib/cn'
import { claseControl } from '../../../shared/ui/controlClases'
import { IconoMostrador } from '../../../shared/ui/icons'
import { botonClases } from '../../../shared/ui/botonClases'
import { MOSTRADOR, type Retiro } from './tomaPedido'

type Props = {
  /** "HH:mm" from the server's clock. */
  ahora: string | undefined
  /**
   * 5-minute slots (S13 of ajustes-pedidos): after now and never before opening (S11), up to
   * closing. A past time is not an option (L13).
   */
  horarios: string[]
  retiro: Retiro
  onRetiro: (retiro: Retiro) => void
}

// The chosen one of the two: a bordo edge on a wash tone.
const elegido = 'border-bordo bg-wash font-semibold text-ink hover:bg-wash'

/** "¿A qué hora retira?": Mostrador or a slot from the list, next to the current time (S1, L13). */
export function HoraRetiro({ ahora, horarios, retiro, onRetiro }: Props) {
  const mostrador = retiro === MOSTRADOR
  const enLista = retiro !== null && !mostrador
  return (
    <section aria-labelledby="h-horas" className="flex flex-wrap items-end gap-2.5">
      <div className="w-full sm:w-auto">
        <h2 id="h-horas" className="mb-1 text-sm font-semibold">
          ¿A qué hora retira?
        </h2>
        <div className="flex gap-2">
          <button
            type="button"
            aria-pressed={mostrador}
            onClick={() => onRetiro(MOSTRADOR)}
            className={cn(botonClases('secondary', 'flex-none'), mostrador && elegido)}
          >
            <IconoMostrador className="size-4.5" />
            Mostrador
          </button>
          <label htmlFor="toma-hora" className="sr-only">
            Hora de retiro
          </label>
          <select
            id="toma-hora"
            value={enLista ? retiro : ''}
            onChange={(e) => onRetiro(e.target.value || null)}
            className={cn(claseControl, 'dinero min-w-0 flex-1 cursor-pointer sm:w-44', enLista && elegido)}
          >
            <option value="" disabled>
              {horarios.length ? 'Elegí la hora…' : 'No quedan horarios'}
            </option>
            {horarios.map((h) => (
              <option key={h} value={h}>
                {h}
              </option>
            ))}
          </select>
        </div>
      </div>
      <p className="dinero pb-2 text-sm text-soft">
        Son las <strong className="font-semibold text-ink">{ahora ?? '—'}</strong>
      </p>
    </section>
  )
}
