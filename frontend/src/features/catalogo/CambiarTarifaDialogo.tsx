import { useState } from 'react'
import type { FormEvent } from 'react'
import { useParams } from 'react-router'
import { mensajeDeError } from '../../shared/lib/errores'
import { useCerrarModal } from '../../shared/lib/useCerrarModal'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { CuerpoDialog, Dialog, PieDialog } from '../../shared/ui/Dialog'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { useDialogo } from '../../shared/ui/useDialogo'
import type { TarifaDeProducto, TarifaVista } from './catalogoApi'
import { useAsignarTarifa, useTarifaDeProducto, useTarifas } from './queries'
import { SelectorTarifa } from './SelectorTarifa'

/** Route /catalogo/productos/:id/tarifa: the margins tab's shortcut to change a product's tarifa. */
export function CambiarTarifaDialogo() {
  const id = Number(useParams().id)
  const cerrar = useCerrarModal('/catalogo')
  const actual = useTarifaDeProducto(id)
  const tarifas = useTarifas()
  const error = actual.error ?? tarifas.error

  return (
    <Dialog titulo="Cambiar tarifa" descripcion="El precio de la empanada sale de su tarifa." onCerrar={cerrar}>
      {error || !Number.isInteger(id) ? (
        <>
          <CuerpoDialog>
            <ErrorState
              error={error}
              title="No se pudo cargar la tarifa"
              onRetry={() => void Promise.all([actual.refetch(), tarifas.refetch()])}
            />
          </CuerpoDialog>
          <PieDialog>
            <span />
            <Button variant="secondary" onClick={cerrar}>
              Cerrar
            </Button>
          </PieDialog>
        </>
      ) : !actual.data || !tarifas.data ? (
        <CuerpoDialog>
          <Cargando etiqueta="Cargando…">
            <Esqueleto className="h-16 w-full" />
          </Cargando>
        </CuerpoDialog>
      ) : (
        <CambiarTarifaForm actual={actual.data} tarifas={tarifas.data} />
      )}
    </Dialog>
  )
}

function CambiarTarifaForm({ actual, tarifas }: { actual: TarifaDeProducto; tarifas: TarifaVista[] }) {
  const { marcarSucio, estaSucio, solicitarCierre, cerrar } = useDialogo()
  const asignar = useAsignarTarifa()
  const [tarifaId, setTarifaId] = useState(actual.tarifaId)

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!estaSucio() || tarifaId === actual.tarifaId) {
      cerrar()
      return
    }
    try {
      await asignar.mutateAsync({ productoId: actual.productoId, tarifaId })
      cerrar()
    } catch {
      // Rendered from asignar.error below.
    }
  }

  return (
    <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
      <CuerpoDialog className="space-y-4">
        <SelectorTarifa
          tarifas={tarifas}
          value={tarifaId}
          data-autofocus
          onChange={(id) => {
            marcarSucio()
            setTarifaId(id)
          }}
        />
        {asignar.isError && <Alert>{mensajeDeError(asignar.error)}</Alert>}
      </CuerpoDialog>
      <PieDialog>
        <span />
        <div className="flex flex-col-reverse gap-2 sm:flex-row">
          <Button variant="secondary" onClick={solicitarCierre}>
            Cancelar
          </Button>
          <Button type="submit" disabled={asignar.isPending}>
            {asignar.isPending ? 'Guardando…' : 'Guardar'}
          </Button>
        </div>
      </PieDialog>
    </form>
  )
}
