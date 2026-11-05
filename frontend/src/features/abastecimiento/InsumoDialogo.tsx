import { useId, useState } from 'react'
import type { FormEvent, ReactNode } from 'react'
import { useParams } from 'react-router'
import { ApiError } from '../../api/client'
import { mensajeDeError } from '../../shared/lib/errores'
import { useCerrarModal } from '../../shared/lib/useCerrarModal'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { CuerpoDialog, Dialog, PieDialog } from '../../shared/ui/Dialog'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Field } from '../../shared/ui/Field'
import { Select } from '../../shared/ui/Select'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { useDialogo } from '../../shared/ui/useDialogo'
import { cantidadDe, useAjustarInsumo, useSaldos } from '../stock/queries'
import { formatStock, parseStock, stockParaEditar } from '../stock/stockVista'
import type { Insumo, UnidadBase } from './abastecimientoApi'
import { useActualizarInsumo, useCrearInsumo, useInsumos } from './queries'
import { nombreUnidad, nombreUnidadBase } from './unidades'

const LISTA = '/insumos'

/** Route /insumos/nuevo: the supplies list with this dialog open on top. */
export function NuevoInsumoDialogo() {
  const cerrar = useCerrarModal(LISTA)

  return (
    <Dialog titulo="Nuevo insumo" descripcion="Algo que comprás para cocinar: harina, queso, aceite." onCerrar={cerrar}>
      <NuevoInsumoForm />
    </Dialog>
  )
}

function NuevoInsumoForm() {
  const { marcarSucio, solicitarCierre, cerrar } = useDialogo()
  const crear = useCrearInsumo()
  const [nombre, setNombre] = useState('')
  const [unidadBase, setUnidadBase] = useState<UnidadBase>('GRAMO')

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    try {
      await crear.mutateAsync({ nombre: nombre.trim(), unidadBase })
      cerrar()
    } catch {
      // The error is rendered from crear.error below.
    }
  }

  return (
    <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
      <CuerpoDialog className="space-y-4">
        <Field
          label="Nombre"
          required
          data-autofocus
          placeholder="Ej: Queso muzzarella"
          value={nombre}
          onChange={(e) => {
            marcarSucio()
            setNombre(e.target.value)
          }}
        />

        <div className="space-y-1">
          <label htmlFor="unidad-base" className="block text-sm font-semibold">
            Se mide en
          </label>
          <Select
            id="unidad-base"
            value={unidadBase}
            onChange={(e) => {
              marcarSucio()
              setUnidadBase(e.target.value as UnidadBase)
            }}
          >
            {(Object.keys(nombreUnidadBase) as UnidadBase[]).map((u) => (
              <option key={u} value={u}>
                {nombreUnidadBase[u]}
              </option>
            ))}
          </Select>
        </div>

        {crear.isError && <Alert>{mensajeDeError(crear.error)}</Alert>}
      </CuerpoDialog>

      <PieDialog>
        <span />
        <div className="flex flex-col-reverse gap-2 sm:flex-row">
          <Button variant="secondary" onClick={solicitarCierre}>
            Cancelar
          </Button>
          <Button type="submit" disabled={crear.isPending}>
            {crear.isPending ? 'Guardando…' : 'Crear insumo'}
          </Button>
        </div>
      </PieDialog>
    </form>
  )
}

function SoloCerrar({ onCerrar, children }: { onCerrar: () => void; children: ReactNode }) {
  return (
    <>
      <CuerpoDialog>{children}</CuerpoDialog>
      <PieDialog>
        <span />
        <Button variant="secondary" onClick={onCerrar}>
          Cerrar
        </Button>
      </PieDialog>
    </>
  )
}

/** Route /insumos/:id/editar: the supplies list with this dialog open on top. */
export function EditarInsumoDialogo() {
  const id = Number(useParams().id)
  const cerrar = useCerrarModal(LISTA)
  // The same list the page shows (every status): there is no GET by id, and it is already cached.
  const insumos = useInsumos('TODOS')
  const insumo = insumos.data?.find((i) => i.id === id)
  // Asked again on open (staleTime 0): the stock field starts from the current balance.
  const saldos = useSaldos('INSUMO')

  return (
    <Dialog
      titulo={insumo ? `Editar insumo ${insumo.nombre}` : 'Editar insumo'}
      descripcion="Las compras pasadas muestran el nombre nuevo: son del mismo insumo."
      onCerrar={cerrar}
    >
      {insumos.isPending || saldos.isPending ? (
        <CuerpoDialog>
          <Cargando etiqueta="Cargando…">
            <Esqueleto className="h-32 w-full" />
          </Cargando>
        </CuerpoDialog>
      ) : insumos.isError ? (
        <SoloCerrar onCerrar={cerrar}>
          <ErrorState error={insumos.error} title="No se pudo cargar el insumo" onRetry={() => void insumos.refetch()} />
        </SoloCerrar>
      ) : !insumo ? (
        <SoloCerrar onCerrar={cerrar}>
          <EmptyState title="Ese insumo no existe">Volvé a la lista y elegí otro insumo.</EmptyState>
        </SoloCerrar>
      ) : saldos.isError ? (
        <SoloCerrar onCerrar={cerrar}>
          <ErrorState error={saldos.error} title="No se pudo cargar el stock" onRetry={() => void saldos.refetch()} />
        </SoloCerrar>
      ) : (
        <EditarInsumoForm
          insumo={insumo}
          stock={cantidadDe(saldos.data, insumo.id)}
          refrescarStock={async () => cantidadDe((await saldos.refetch()).data, insumo.id)}
        />
      )}
    </Dialog>
  )
}

type EditarProps = {
  insumo: Insumo
  /** The balance when the dialog opened, in the base unit. */
  stock: number
  /** Asks the balance again (after a 409) and returns it. */
  refrescarStock: () => Promise<number>
}

/**
 * Name always; unit only while the supply has no purchases. The list only says whether it has
 * a valid purchase (it has a cost): then the unit is locked and says why. A supply whose only
 * purchases were voided looks free here, and the backend answers with the reason (409).
 *
 * The stock field is the count ("editar -> cambiás el número"): saving a different number sends
 * it with the balance seen when the dialog opened, and the backend records the difference as an
 * adjustment. If the balance moved meanwhile (a purchase), it answers 409 and nothing changes.
 */
function EditarInsumoForm({ insumo, stock, refrescarStock }: EditarProps) {
  const { marcarSucio, estaSucio, solicitarCierre, cerrar } = useDialogo()
  const actualizar = useActualizarInsumo(insumo.id)
  const ajustar = useAjustarInsumo(insumo.id)
  const idAyudaUnidad = useId()
  const [nombre, setNombre] = useState(insumo.nombre)
  const [unidadBase, setUnidadBase] = useState<UnidadBase>(insumo.unidadBase)
  // The balance the person is editing from; after a 409 it becomes the current one.
  const [visto, setVisto] = useState(stock)
  const [stockTexto, setStockTexto] = useState(() => stockParaEditar(stock))
  const [errorStock, setErrorStock] = useState<string | null>(null)
  const unidadBloqueada = insumo.costoActualizadoEn != null

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    // Nothing was touched: nothing to save, no request.
    if (!estaSucio()) {
      cerrar()
      return
    }
    const contado = parseStock(stockTexto, { cero: true })
    if (contado == null) {
      setErrorStock('Escribí un número de 0 en adelante, con hasta 4 decimales.')
      return
    }
    // Insumo first (its own PUT, with its version), then the stock: two resources, two requests.
    // Once the first is saved, the list refetches and a retry only resends what still differs.
    const cambiaInsumo = nombre.trim() !== insumo.nombre || (!unidadBloqueada && unidadBase !== insumo.unidadBase)
    try {
      if (cambiaInsumo) {
        await actualizar.mutateAsync({
          nombre: nombre.trim(),
          unidadBase: unidadBloqueada ? undefined : unidadBase,
          // Read at submit time: after a 409 the list is refetched and this is the current version.
          version: insumo.version,
        })
      }
    } catch {
      return // Rendered from actualizar.error below.
    }
    if (contado !== visto) {
      try {
        await ajustar.mutateAsync({ contado, visto })
      } catch (error) {
        // Rendered from ajustar.error below. On a 409 the next try starts from the current balance.
        if (error instanceof ApiError && error.status === 409) setVisto(await refrescarStock())
        return
      }
    }
    cerrar()
  }

  return (
    <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
      <CuerpoDialog className="space-y-4">
        <Field
          label="Nombre"
          required
          data-autofocus
          value={nombre}
          onChange={(e) => {
            marcarSucio()
            setNombre(e.target.value)
          }}
        />

        <div className="space-y-1">
          <label htmlFor="editar-unidad-base" className="block text-sm font-semibold">
            Se mide en
          </label>
          <Select
            id="editar-unidad-base"
            value={unidadBase}
            disabled={unidadBloqueada}
            aria-describedby={unidadBloqueada ? idAyudaUnidad : undefined}
            onChange={(e) => {
              marcarSucio()
              setUnidadBase(e.target.value as UnidadBase)
            }}
          >
            {(Object.keys(nombreUnidadBase) as UnidadBase[]).map((u) => (
              <option key={u} value={u}>
                {nombreUnidadBase[u]}
              </option>
            ))}
          </Select>
          {unidadBloqueada && (
            <p id={idAyudaUnidad} className="text-sm text-soft">
              No se puede cambiar: este insumo ya tiene compras. Si la unidad está mal, creá un insumo nuevo y desactivá
              este.
            </p>
          )}
        </div>

        <Field
          label={`Stock (${nombreUnidad[insumo.unidadBase]})`}
          inputMode="decimal"
          autoComplete="off"
          value={stockTexto}
          error={errorStock ?? undefined}
          hint={`Registrado: ${formatStock(visto, insumo.unidadBase)}. Si contaste otra cantidad, escribila: la diferencia queda anotada como un ajuste.`}
          onChange={(e) => {
            marcarSucio()
            setErrorStock(null)
            setStockTexto(e.target.value)
          }}
        />

        {actualizar.isError && <Alert>{mensajeDeError(actualizar.error)}</Alert>}
        {ajustar.isError && <Alert>{mensajeDeError(ajustar.error)}</Alert>}
      </CuerpoDialog>

      <PieDialog>
        <span />
        <div className="flex flex-col-reverse gap-2 sm:flex-row">
          <Button variant="secondary" onClick={solicitarCierre}>
            Cancelar
          </Button>
          <Button type="submit" disabled={actualizar.isPending || ajustar.isPending}>
            {actualizar.isPending || ajustar.isPending ? 'Guardando…' : 'Guardar cambios'}
          </Button>
        </div>
      </PieDialog>
    </form>
  )
}
