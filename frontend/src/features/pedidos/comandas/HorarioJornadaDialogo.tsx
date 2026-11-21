import { useState } from 'react'
import type { FormEvent } from 'react'
import { mensajeDeError } from '../../../shared/lib/errores'
import { Alert } from '../../../shared/ui/Alert'
import { Button } from '../../../shared/ui/Button'
import { CuerpoDialog, Dialog, PieDialog } from '../../../shared/ui/Dialog'
import { ErrorState } from '../../../shared/ui/ErrorState'
import { Field } from '../../../shared/ui/Field'
import { Cargando, Esqueleto } from '../../../shared/ui/Skeleton'
import { useDialogo } from '../../../shared/ui/useDialogo'
import type { HorarioPedidos } from '../pedidosApi'
import { useActualizarConfiguracionPedidos, useConfiguracionPedidos } from '../queries'

/** 15 minutes, in seconds: the step of the time inputs (the pickup slots are every 15 minutes). */
const QUINCE_MINUTOS = 900

/**
 * "Horario de la jornada" (P1, owner only): opening and closing, which give the pickup times of the
 * order screen. The backend checks them (15-minute marks, opening before closing) and its message
 * is shown as is.
 */
export function HorarioJornadaDialogo({ onCerrar }: { onCerrar: () => void }) {
  const horario = useConfiguracionPedidos()
  return (
    <Dialog
      titulo="Horario de la jornada"
      descripcion="Los horarios de retiro de la toma de pedido van cada 15 minutos hasta el cierre."
      onCerrar={onCerrar}
    >
      {horario.isPending ? (
        <CuerpoDialog>
          <Cargando etiqueta="Cargando el horario…">
            <Esqueleto className="h-24 w-full" />
          </Cargando>
        </CuerpoDialog>
      ) : horario.isError ? (
        <CuerpoDialog>
          <ErrorState error={horario.error} title="No se pudo cargar el horario" onRetry={() => void horario.refetch()} />
        </CuerpoDialog>
      ) : (
        <FormHorario inicial={horario.data} />
      )}
    </Dialog>
  )
}

function FormHorario({ inicial }: { inicial: HorarioPedidos }) {
  const dialogo = useDialogo()
  const guardar = useActualizarConfiguracionPedidos()
  const [apertura, setApertura] = useState(inicial.apertura)
  const [cierre, setCierre] = useState(inicial.cierre)
  const [faltan, setFaltan] = useState(false)

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setFaltan(!apertura || !cierre)
    if (!apertura || !cierre) return
    guardar.mutate({ apertura, cierre }, { onSuccess: dialogo.cerrar })
  }

  return (
    <form onSubmit={handleSubmit} noValidate className="flex min-h-0 flex-1 flex-col">
      <CuerpoDialog className="space-y-4">
        <div className="grid gap-4 sm:grid-cols-2">
          <Field
            label="Apertura"
            type="time"
            step={QUINCE_MINUTOS}
            required
            data-autofocus
            value={apertura}
            onChange={(e) => {
              setApertura(e.target.value)
              dialogo.marcarSucio()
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
              dialogo.marcarSucio()
            }}
          />
        </div>
        {faltan && <Alert>Elegí la hora de apertura y la de cierre.</Alert>}
        {guardar.isError && !faltan && <Alert>{mensajeDeError(guardar.error)}</Alert>}
      </CuerpoDialog>
      <PieDialog>
        <span />
        <div className="flex flex-col-reverse gap-2.5 sm:flex-row">
          <Button variant="secondary" onClick={dialogo.solicitarCierre}>
            Cancelar
          </Button>
          <Button type="submit" disabled={guardar.isPending}>
            {guardar.isPending ? 'Guardando…' : 'Guardar horario'}
          </Button>
        </div>
      </PieDialog>
    </form>
  )
}
