import { Button } from '../../shared/ui/Button'
import { Input } from '../../shared/ui/Input'
import { Insignia } from '../../shared/ui/Insignia'
import { Tooltip } from '../../shared/ui/Tooltip'
import { IconoMas, IconoQuitar } from '../../shared/ui/icons'
import { intervaloNuevo, NOMBRE_DIA } from './jornadaVista'
import type { DiaSemana, IntervaloJornada } from './pedidosApi'

/** 15 minutes, in seconds: the step of the time inputs (the pickup slots are every 15 minutes). */
const QUINCE_MINUTOS = 900

type Props = {
  dia: DiaSemana
  intervalos: IntervaloJornada[]
  onCambiar: (intervalos: IntervaloJornada[]) => void
}

/**
 * One weekday of "Horario de la jornada" (S15): its intervals as "desde – hasta" time inputs, an
 * icon-only "+" to add one and an icon-only "×" on each to remove it; "Cerrado" when it has none.
 */
export function FilaDiaJornada({ dia, intervalos, onCambiar }: Props) {
  const nombre = NOMBRE_DIA[dia]

  function cambiar(indice: number, campo: keyof IntervaloJornada, valor: string) {
    onCambiar(intervalos.map((i, k) => (k === indice ? { ...i, [campo]: valor } : i)))
  }

  return (
    <li className="flex flex-col gap-1.5 border-b border-line py-2 last:border-b-0 sm:flex-row sm:items-start">
      <span className="w-28 shrink-0 pt-1.5 text-sm font-semibold" id={`jornada-${dia}`}>
        {nombre}
      </span>
      <div className="flex min-w-0 flex-1 flex-wrap items-center gap-x-3 gap-y-2" aria-labelledby={`jornada-${dia}`} role="group">
        {intervalos.length === 0 && <Insignia tono="apagada">Cerrado</Insignia>}
        {intervalos.map((intervalo, k) => (
          <span key={k} className="flex w-full min-w-0 items-center gap-1.5 sm:w-auto">
            <Input
              type="time"
              step={QUINCE_MINUTOS}
              className="min-w-0 flex-1 max-sm:px-2 sm:w-36 sm:flex-none"
              aria-label={`${nombre}, horario ${k + 1}: desde`}
              value={intervalo.desde}
              onChange={(e) => cambiar(k, 'desde', e.target.value)}
            />
            <span aria-hidden="true" className="text-soft">–</span>
            <Input
              type="time"
              step={QUINCE_MINUTOS}
              className="min-w-0 flex-1 max-sm:px-2 sm:w-36 sm:flex-none"
              aria-label={`${nombre}, horario ${k + 1}: hasta`}
              value={intervalo.hasta}
              onChange={(e) => cambiar(k, 'hasta', e.target.value)}
            />
            <Tooltip texto="Quitar horario" alinear="fin">
              <Button
                variant="ghost"
                icono
                aria-label={`Quitar el horario ${k + 1} del ${nombre.toLowerCase()}`}
                onClick={() => onCambiar(intervalos.filter((_, j) => j !== k))}
              >
                <IconoQuitar className="size-4.5" />
              </Button>
            </Tooltip>
          </span>
        ))}
        <Tooltip texto="Agregar horario">
          <Button
            variant="ghost"
            icono
            aria-label={`Agregar un horario al ${nombre.toLowerCase()}`}
            onClick={() => onCambiar([...intervalos, intervaloNuevo(intervalos)])}
          >
            <IconoMas className="size-4.5" />
          </Button>
        </Tooltip>
      </div>
    </li>
  )
}
