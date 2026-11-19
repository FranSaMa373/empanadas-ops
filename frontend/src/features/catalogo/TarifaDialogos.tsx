import { useState } from 'react'
import type { FormEvent } from 'react'
import { useParams } from 'react-router'
import { formatPesos, parsePesos, pesosParaEditar } from '../../shared/lib/dinero'
import { mensajeDeError } from '../../shared/lib/errores'
import { useCerrarModal } from '../../shared/lib/useCerrarModal'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { CuerpoDialog, Dialog, PieDialog } from '../../shared/ui/Dialog'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Field } from '../../shared/ui/Field'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { useDialogo } from '../../shared/ui/useDialogo'
import type { TarifaVista } from './catalogoApi'
import { useActualizarTarifa, useCrearTarifa, useTarifas } from './queries'

const LISTA = '/catalogo/tarifas'

/** Route /catalogo/tarifas/nueva. */
export function NuevaTarifaDialogo() {
  const cerrar = useCerrarModal(LISTA)
  return (
    <Dialog titulo="Nueva tarifa" descripcion="Para las empanadas que no valen lo mismo que las comunes, como las de lomo." onCerrar={cerrar}>
      <TarifaForm />
    </Dialog>
  )
}

/** Route /catalogo/tarifas/:id/editar (also reached from the margins tab when Común has no price). */
export function EditarTarifaDialogo() {
  const id = Number(useParams().id)
  const cerrar = useCerrarModal(LISTA)
  const tarifas = useTarifas()
  const tarifa = tarifas.data?.find((t) => t.id === id)

  return (
    <Dialog titulo={tarifa ? `Editar ${tarifa.nombre}` : 'Editar tarifa'} onCerrar={cerrar}>
      {tarifas.isError || (tarifas.data && !tarifa) ? (
        <>
          <CuerpoDialog>
            <ErrorState error={tarifas.error ?? new Error('No existe esa tarifa')} title="No se pudo cargar la tarifa" onRetry={() => void tarifas.refetch()} />
          </CuerpoDialog>
          <PieDialog>
            <span />
            <Button variant="secondary" onClick={cerrar}>
              Cerrar
            </Button>
          </PieDialog>
        </>
      ) : !tarifa ? (
        <CuerpoDialog>
          <Cargando etiqueta="Cargando…">
            <Esqueleto className="h-24 w-full" />
          </Cargando>
        </CuerpoDialog>
      ) : (
        <TarifaForm tarifa={tarifa} />
      )}
    </Dialog>
  )
}

/** Name and unit price; the dozen and half dozen are shown as they will be (× 12 and × 6). */
function TarifaForm({ tarifa }: { tarifa?: TarifaVista }) {
  const { marcarSucio, estaSucio, solicitarCierre, cerrar } = useDialogo()
  const crear = useCrearTarifa()
  const actualizar = useActualizarTarifa(tarifa?.id ?? 0)
  const mutacion = tarifa ? actualizar : crear
  const [nombre, setNombre] = useState(tarifa?.nombre ?? '')
  const [precioTexto, setPrecioTexto] = useState(tarifa?.precioUnidad != null ? pesosParaEditar(tarifa.precioUnidad) : '')
  const [errorPrecio, setErrorPrecio] = useState<string | null>(null)
  const precio = parsePesos(precioTexto)

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (tarifa && !estaSucio()) {
      cerrar()
      return
    }
    if (precio == null) {
      setErrorPrecio('Escribí un monto mayor a cero (ej: 1.500 o 1500,50).')
      return
    }
    try {
      const datos = { nombre: nombre.trim(), precioUnidad: precio }
      if (tarifa) await actualizar.mutateAsync({ ...datos, version: tarifa.version })
      else await crear.mutateAsync(datos)
      cerrar()
    } catch {
      // Rendered from mutacion.error below.
    }
  }

  return (
    <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
      <CuerpoDialog className="space-y-4">
        <Field
          label="Nombre"
          required
          data-autofocus={tarifa ? undefined : true}
          placeholder="Ej: Lomo"
          value={nombre}
          readOnly={tarifa?.comun}
          hint={tarifa?.comun ? 'La tarifa Común no se renombra: es la de todas las empanadas por defecto.' : undefined}
          onChange={(e) => {
            marcarSucio()
            setNombre(e.target.value)
          }}
        />
        <Field
          label="Precio por unidad"
          required
          inputMode="decimal"
          autoComplete="off"
          placeholder="1.500"
          data-autofocus={tarifa ? true : undefined}
          value={precioTexto}
          error={errorPrecio ?? undefined}
          hint={
            precio == null
              ? 'La docena vale 12 unidades y la media docena 6.'
              : `Media docena ${formatPesos(precio * 6)} · docena ${formatPesos(precio * 12)}.`
          }
          onChange={(e) => {
            marcarSucio()
            setErrorPrecio(null)
            setPrecioTexto(e.target.value)
          }}
        />
        {mutacion.isError && <Alert>{mensajeDeError(mutacion.error)}</Alert>}
      </CuerpoDialog>
      <PieDialog>
        <span />
        <div className="flex flex-col-reverse gap-2 sm:flex-row">
          <Button variant="secondary" onClick={solicitarCierre}>
            Cancelar
          </Button>
          <Button type="submit" disabled={mutacion.isPending}>
            {mutacion.isPending ? 'Guardando…' : tarifa ? 'Guardar cambios' : 'Crear tarifa'}
          </Button>
        </div>
      </PieDialog>
    </form>
  )
}
