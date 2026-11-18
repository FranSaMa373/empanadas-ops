import { useState } from 'react'
import type { FormEvent, ReactNode } from 'react'
import { useParams } from 'react-router'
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
import { cantidadDe, useSaldos } from '../stock/queries'
import type { UnidadBase } from './abastecimientoApi'
import { EditarInsumoForm } from './EditarInsumoForm'
import { useCrearInsumo, useInsumos } from './queries'
import { nombreUnidadBase } from './unidades'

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
          insumos={insumos.data}
          stock={cantidadDe(saldos.data, insumo.id)}
          refrescarStock={async () => cantidadDe((await saldos.refetch()).data, insumo.id)}
        />
      )}
    </Dialog>
  )
}
