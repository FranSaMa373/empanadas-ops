import { useState } from 'react'
import type { FormEvent, ReactNode } from 'react'
import { useLocation, useNavigate, useParams } from 'react-router'
import { mensajeDeError } from '../../shared/lib/errores'
import { estadoModal, useCerrarModal } from '../../shared/lib/useCerrarModal'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { CuerpoDialog, Dialog, PieDialog } from '../../shared/ui/Dialog'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Field } from '../../shared/ui/Field'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { useDialogo } from '../../shared/ui/useDialogo'
import type { ProductoDetalle } from './productosApi'
import { useCrearProducto, useProducto, useRenombrarProducto } from './queries'

const LISTA = '/productos'

/** Route /productos/nuevo: the list with this dialog on top; on success it opens the new product. */
export function NuevoProductoDialogo() {
  const cerrar = useCerrarModal(LISTA)
  return (
    <Dialog titulo="Nuevo producto" descripcion="Una empanada: después le cargás la receta." onCerrar={cerrar}>
      <NuevoProductoForm />
    </Dialog>
  )
}

function NuevoProductoForm() {
  const { marcarSucio, solicitarCierre } = useDialogo()
  const navigate = useNavigate()
  const location = useLocation()
  const crear = useCrearProducto()
  const [nombre, setNombre] = useState('')

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    try {
      const creado = await crear.mutateAsync(nombre.trim())
      // Next step is always the recipe: open the new product's details in place of this dialog.
      navigate({ pathname: `/productos/${creado.id}`, search: location.search }, { replace: true, state: estadoModal })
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
          placeholder="Ej: Jamón y queso"
          value={nombre}
          onChange={(e) => {
            marcarSucio()
            setNombre(e.target.value)
          }}
        />
        {crear.isError && <Alert>{mensajeDeError(crear.error)}</Alert>}
      </CuerpoDialog>
      <PieDialog>
        <span />
        <div className="flex flex-col-reverse gap-2 sm:flex-row">
          <Button variant="secondary" onClick={solicitarCierre}>
            Cancelar
          </Button>
          <Button type="submit" disabled={crear.isPending}>
            {crear.isPending ? 'Guardando…' : 'Crear producto'}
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

/** Route /productos/:id/editar: rename from the list. */
export function EditarProductoDialogo() {
  const id = Number(useParams().id)
  const cerrar = useCerrarModal(LISTA)
  const producto = useProducto(id)

  return (
    <Dialog titulo={producto.data ? `Editar ${producto.data.nombre}` : 'Editar producto'} onCerrar={cerrar}>
      {producto.isError || !Number.isInteger(id) ? (
        <SoloCerrar onCerrar={cerrar}>
          <ErrorState error={producto.error} title="No se pudo cargar el producto" onRetry={() => void producto.refetch()} />
        </SoloCerrar>
      ) : !producto.data ? (
        <CuerpoDialog>
          <Cargando etiqueta="Cargando…">
            <Esqueleto className="h-20 w-full" />
          </Cargando>
        </CuerpoDialog>
      ) : (
        <RenombrarForm producto={producto.data} />
      )}
    </Dialog>
  )
}

function RenombrarForm({ producto }: { producto: ProductoDetalle }) {
  const { marcarSucio, estaSucio, solicitarCierre, cerrar } = useDialogo()
  const renombrar = useRenombrarProducto(producto.id)
  const [nombre, setNombre] = useState(producto.nombre)

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!estaSucio()) {
      cerrar()
      return
    }
    try {
      await renombrar.mutateAsync({ nombre: nombre.trim(), version: producto.version })
      cerrar()
    } catch {
      // Rendered below.
    }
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
        {renombrar.isError && <Alert>{mensajeDeError(renombrar.error)}</Alert>}
      </CuerpoDialog>
      <PieDialog>
        <span />
        <div className="flex flex-col-reverse gap-2 sm:flex-row">
          <Button variant="secondary" onClick={solicitarCierre}>
            Cancelar
          </Button>
          <Button type="submit" disabled={renombrar.isPending}>
            {renombrar.isPending ? 'Guardando…' : 'Guardar cambios'}
          </Button>
        </div>
      </PieDialog>
    </form>
  )
}
