import { useState } from 'react'
import type { FormEvent } from 'react'
import { mensajeDeError } from '../../shared/lib/errores'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { Card } from '../../shared/ui/Card'
import { ErrorState } from '../../shared/ui/ErrorState'
import { IconoCheck } from '../../shared/ui/icons'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { FilaDiaJornada } from './FilaDiaJornada'
import { textoDiasQueAbre } from './jornadaVista'
import type { DiaJornada, Jornada } from './pedidosApi'
import { useActualizarConfiguracionPedidos, useConfiguracionPedidos } from './queries'

function diasQueAbre(dias: readonly DiaJornada[]): number {
  return dias.filter((d) => d.intervalos.length > 0).length
}

/**
 * "Horario de la jornada" (S15, Configuración > Negocio): the week, one row per day with zero or
 * more intervals, saved whole with one "Guardar". The pickup slots of Tomar pedido come from
 * today's intervals and Equilibrio divides by the days that open. The backend checks the hours
 * (15-minute marks, desde before hasta, no overlap) and its message is shown as is.
 */
export function HorarioJornadaForm() {
  const jornada = useConfiguracionPedidos()
  return (
    <Card className="space-y-4">
      <div>
        <h2 className="text-lg font-semibold">Horario de la jornada</h2>
        <p className="mt-0.5 max-w-prose text-sm text-soft">
          Cada día puede tener varios horarios, por ejemplo de 12:00 a 14:00 y de 19:00 a 22:00. Tomar pedido ofrece
          los horarios de retiro de hoy cada 15 minutos; un día sin horarios queda cerrado (solo Mostrador).
        </p>
      </div>
      {jornada.isPending ? (
        <Cargando etiqueta="Cargando el horario…">
          <Esqueleto className="h-72 w-full" />
        </Cargando>
      ) : jornada.isError ? (
        <ErrorState error={jornada.error} title="No se pudo cargar el horario" onRetry={() => void jornada.refetch()} />
      ) : (
        <Formulario inicial={jornada.data} />
      )}
    </Card>
  )
}

function Formulario({ inicial }: { inicial: Jornada }) {
  const guardar = useActualizarConfiguracionPedidos()
  const [dias, setDias] = useState<DiaJornada[]>(inicial.dias)
  const [incompleto, setIncompleto] = useState(false)
  const [guardado, setGuardado] = useState<Jornada | null>(null)

  function cambiarDia(indice: number, intervalos: DiaJornada['intervalos']) {
    setDias((actuales) => actuales.map((d, k) => (k === indice ? { ...d, intervalos } : d)))
    setGuardado(null)
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setGuardado(null)
    const faltan = dias.some((d) => d.intervalos.some((i) => !i.desde || !i.hasta))
    setIncompleto(faltan)
    if (faltan) return
    guardar.mutate(dias, {
      onSuccess: (jornada) => {
        setDias(jornada.dias)
        setGuardado(jornada)
      },
    })
  }

  return (
    <form onSubmit={handleSubmit} noValidate className="space-y-4">
      <ul aria-label="Días de la semana" className="border-t border-line">
        {dias.map((d, k) => (
          <FilaDiaJornada key={d.dia} dia={d.dia} intervalos={d.intervalos} onCambiar={(i) => cambiarDia(k, i)} />
        ))}
      </ul>
      {incompleto && <Alert>Completá el desde y el hasta de cada horario, o quitalo.</Alert>}
      {guardar.isError && !incompleto && <Alert>{mensajeDeError(guardar.error)}</Alert>}
      <div className="flex flex-col gap-3 border-t border-line pt-4 sm:flex-row sm:items-center sm:justify-between">
        <div className="min-w-0">
          <p className="text-base font-semibold">{textoDiasQueAbre(diasQueAbre(dias))}</p>
          <p role="status" className="text-sm font-semibold text-ok">
            {guardado ? `Guardado. ${textoDiasQueAbre(guardado.diasQueAbre)}.` : ''}
          </p>
        </div>
        <Button type="submit" className="shrink-0" disabled={guardar.isPending}>
          <IconoCheck className="size-4.5" />
          {guardar.isPending ? 'Guardando…' : 'Guardar'}
        </Button>
      </div>
    </form>
  )
}
