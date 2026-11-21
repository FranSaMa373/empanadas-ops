import { useId, useState } from 'react'
import type { FormEvent } from 'react'
import { mensajeDeError } from '../../shared/lib/errores'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { Card } from '../../shared/ui/Card'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Select } from '../../shared/ui/Select'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { useActualizarDiasAbiertos, useConfiguracionFinanzas } from './queries'

const DIAS = [1, 2, 3, 4, 5, 6, 7]

/**
 * "Días que abre por semana" (S9, Configuración > Negocio): Equilibrio divides the weekly fixed
 * costs by these days. The backend checks the range and its message is shown as is.
 */
export function DiasAbiertosForm() {
  const configuracion = useConfiguracionFinanzas()
  return (
    <Card className="space-y-3">
      <div>
        <h2 className="text-lg font-semibold">Días que abre por semana</h2>
        <p className="text-sm text-soft">Equilibrio reparte los costos fijos de la semana entre estos días.</p>
      </div>
      {configuracion.isPending ? (
        <Cargando etiqueta="Cargando los días…">
          <Esqueleto className="h-20 w-full" />
        </Cargando>
      ) : configuracion.isError ? (
        <ErrorState
          error={configuracion.error}
          title="No se pudieron cargar los días"
          onRetry={() => void configuracion.refetch()}
        />
      ) : (
        <Formulario inicial={configuracion.data.diasAbiertos} />
      )}
    </Card>
  )
}

function Formulario({ inicial }: { inicial: number }) {
  const id = useId()
  const guardar = useActualizarDiasAbiertos()
  const [dias, setDias] = useState(inicial)
  const [guardado, setGuardado] = useState(false)

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setGuardado(false)
    guardar.mutate(dias, { onSuccess: () => setGuardado(true) })
  }

  return (
    <form onSubmit={handleSubmit} noValidate className="space-y-3">
      <div className="max-w-xs space-y-1">
        <label htmlFor={id} className="block text-sm font-semibold text-ink">
          Días abiertos
        </label>
        <Select
          id={id}
          value={dias}
          onChange={(e) => {
            setDias(Number(e.target.value))
            setGuardado(false)
          }}
        >
          {DIAS.map((n) => (
            <option key={n} value={n}>
              {n === 1 ? '1 día' : `${n} días`}
            </option>
          ))}
        </Select>
      </div>
      {guardar.isError && <Alert>{mensajeDeError(guardar.error)}</Alert>}
      <div className="flex flex-wrap items-center gap-3">
        <Button type="submit" disabled={guardar.isPending}>
          {guardar.isPending ? 'Guardando…' : 'Guardar días'}
        </Button>
        <p role="status" className="text-sm font-semibold text-ok">
          {guardado ? `Guardado: ${dias === 1 ? '1 día' : `${dias} días`} por semana.` : ''}
        </p>
      </div>
    </form>
  )
}
