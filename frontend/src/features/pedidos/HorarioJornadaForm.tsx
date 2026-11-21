import { useState } from 'react'
import type { FormEvent } from 'react'
import { mensajeDeError } from '../../shared/lib/errores'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { Card } from '../../shared/ui/Card'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Field } from '../../shared/ui/Field'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import type { HorarioPedidos } from './pedidosApi'
import { useActualizarConfiguracionPedidos, useConfiguracionPedidos } from './queries'

/** 15 minutes, in seconds: the step of the time inputs (the pickup slots are every 15 minutes). */
const QUINCE_MINUTOS = 900

/**
 * "Horario de la jornada" (P1, S9, Configuración > Negocio): opening and closing, which give the
 * pickup times of the order screen. The backend checks them (15-minute marks, opening before
 * closing) and its message is shown as is.
 */
export function HorarioJornadaForm() {
  const horario = useConfiguracionPedidos()
  return (
    <Card className="space-y-3">
      <div>
        <h2 className="text-lg font-semibold">Horario de la jornada</h2>
        <p className="text-sm text-soft">
          Los horarios de retiro de Tomar pedido van cada 15 minutos hasta el cierre.
        </p>
      </div>
      {horario.isPending ? (
        <Cargando etiqueta="Cargando el horario…">
          <Esqueleto className="h-20 w-full" />
        </Cargando>
      ) : horario.isError ? (
        <ErrorState error={horario.error} title="No se pudo cargar el horario" onRetry={() => void horario.refetch()} />
      ) : (
        <Formulario inicial={horario.data} />
      )}
    </Card>
  )
}

function Formulario({ inicial }: { inicial: HorarioPedidos }) {
  const guardar = useActualizarConfiguracionPedidos()
  const [apertura, setApertura] = useState(inicial.apertura)
  const [cierre, setCierre] = useState(inicial.cierre)
  const [faltan, setFaltan] = useState(false)
  const [guardado, setGuardado] = useState<HorarioPedidos | null>(null)

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setGuardado(null)
    setFaltan(!apertura || !cierre)
    if (!apertura || !cierre) return
    guardar.mutate({ apertura, cierre }, { onSuccess: setGuardado })
  }

  return (
    <form onSubmit={handleSubmit} noValidate className="space-y-3">
      <div className="grid max-w-md gap-3 sm:grid-cols-2">
        <Field
          label="Apertura"
          type="time"
          step={QUINCE_MINUTOS}
          required
          value={apertura}
          onChange={(e) => {
            setApertura(e.target.value)
            setGuardado(null)
          }}
        />
        <Field
          label="Cierre"
          type="time"
          step={QUINCE_MINUTOS}
          required
          value={cierre}
          onChange={(e) => {
            setCierre(e.target.value)
            setGuardado(null)
          }}
        />
      </div>
      {faltan && <Alert>Elegí la hora de apertura y la de cierre.</Alert>}
      {guardar.isError && !faltan && <Alert>{mensajeDeError(guardar.error)}</Alert>}
      <div className="flex flex-wrap items-center gap-3">
        <Button type="submit" disabled={guardar.isPending}>
          {guardar.isPending ? 'Guardando…' : 'Guardar horario'}
        </Button>
        <p role="status" className="text-sm font-semibold text-ok">
          {guardado ? `Guardado: de ${guardado.apertura.slice(0, 5)} a ${guardado.cierre.slice(0, 5)}.` : ''}
        </p>
      </div>
    </form>
  )
}
