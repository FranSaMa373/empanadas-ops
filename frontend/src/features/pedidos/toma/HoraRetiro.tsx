import { cn } from '../../../shared/lib/cn'
import { MOSTRADOR, type Retiro } from './tomaPedido'

const minutos = (h: string) => Number(h.slice(0, 2)) * 60 + Number(h.slice(3, 5))

/** "13:30 a 14:00 y de 19:00 a 22:00": the slots grouped in runs of 15 minutes (S15: a day may have several intervals). */
function tramos(horarios: readonly string[]): string {
  const runs: [string, string][] = []
  for (const h of horarios) {
    const ultimo = runs[runs.length - 1]
    if (ultimo && minutos(h) - minutos(ultimo[1]) === 15) ultimo[1] = h
    else runs.push([h, h])
  }
  const textos = runs.map(([a, b]) => (a === b ? a : `${a} a ${b}`))
  return textos.length === 1 ? textos[0] : `${textos.slice(0, -1).join(', de ')} y de ${textos[textos.length - 1]}`
}

type Props = {
  /** "HH:mm" from the server's clock. */
  ahora: string | undefined
  /**
   * 15-minute slots from the server: after now and never before opening (S11), up to closing. A past
   * time is not an option (L13).
   */
  horarios: string[]
  retiro: Retiro
  denso: boolean
  onRetiro: (retiro: Retiro) => void
}

/** "Hora: 20:02" on its own, then "¿A qué hora retira?" with Mostrador and the slot dropdown (S1, L13). */
export function HoraRetiro({ ahora, horarios, retiro, denso, onRetiro }: Props) {
  const mostrador = retiro === MOSTRADOR
  const enLista = retiro !== null && !mostrador
  const alto = denso ? 'min-h-12' : 'min-h-14'
  return (
    <section aria-labelledby="h-horas" className={cn('flex items-center gap-3.5 border-t-2 border-b border-t-ink border-b-line-strong', denso ? 'py-1' : 'py-2')}>
      <p className="dinero flex flex-none items-baseline gap-2 rounded-panel bg-wash px-4 py-1">
        <span className="text-[20px] font-bold text-soft">Hora:</span>
        <strong className={cn('leading-[1.1] font-extrabold tracking-tight', denso ? 'text-[28px]' : 'text-[34px]')}>{ahora ?? '—'}</strong>
      </p>
      <span aria-hidden="true" className="mx-1.5 w-0.5 flex-none self-stretch bg-line-strong" />
      <h2 id="h-horas" className="flex-none text-[22px] leading-tight font-bold">
        ¿A qué hora retira?
      </h2>
      <button
        type="button"
        aria-pressed={mostrador}
        onClick={() => onRetiro(MOSTRADOR)}
        className={cn(
          'inline-flex min-w-50 flex-none items-center justify-center rounded-control border px-4 text-[20px] font-semibold transition-colors duration-150',
          alto,
          mostrador
            ? 'border-bordo bg-bordo text-white hover:bg-bordo-strong'
            : 'border-line-strong bg-panel hover:bg-wash',
        )}
      >
        Mostrador / ahora
      </button>
      <label htmlFor="toma-hora" className="sr-only">
        Hora de retiro (cada 15 minutos, dentro del horario de hoy)
      </label>
      <select
        id="toma-hora"
        value={enLista ? retiro : ''}
        onChange={(e) => onRetiro(e.target.value || null)}
        className={cn(
          'dinero min-w-62.5 cursor-pointer rounded-control border px-3 text-[22px] font-semibold',
          alto,
          enLista ? 'border-bordo bg-bordo text-white' : 'border-line-strong bg-panel text-ink hover:border-soft',
        )}
      >
        <option value="" disabled className="bg-panel font-normal text-ink">
          {horarios.length ? 'Elegí la hora…' : 'No quedan horarios'}
        </option>
        {horarios.map((h) => (
          <option key={h} value={h} className="bg-panel font-normal text-ink">
            {h}
          </option>
        ))}
      </select>
      <p className="flex-1 text-[16px] text-soft">
        {horarios.length
          ? `De ${tramos(horarios)}, cada 15 min`
          : 'Ya no quedan horarios hoy: solo Mostrador'}
      </p>
    </section>
  )
}
