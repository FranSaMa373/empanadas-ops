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
import { useSaldo } from '../stock/queries'
import { EditarProductoForm } from './EditarProductoForm'
import { useCrearProducto, useProducto, useProductos } from './queries'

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

/** The most the products API returns in one page: a shop's whole menu (like the Movimientos filter). */
const PRODUCTOS_MAXIMO = 100

/** Route /productos/:id/editar: rename and count the stock, from the list. */
export function EditarProductoDialogo() {
  const id = Number(useParams().id)
  const cerrar = useCerrarModal(LISTA)
  const producto = useProducto(id)
  // Asked on open (staleTime 0): the stock field starts from the current balance.
  const saldo = useSaldo('PRODUCTO', id)
  // Every product, to refuse a taken name before saving anything (see EditarProductoForm). The
  // list on screen is one filtered page, so it is not enough; the backend still has the last word.
  const productos = useProductos({ estado: 'TODOS', orden: 'nombre,asc' }, 0, PRODUCTOS_MAXIMO)

  return (
    <Dialog titulo={producto.data ? `Editar ${producto.data.nombre}` : 'Editar producto'} onCerrar={cerrar}>
      {producto.isError || !Number.isInteger(id) ? (
        <SoloCerrar onCerrar={cerrar}>
          <ErrorState error={producto.error} title="No se pudo cargar el producto" onRetry={() => void producto.refetch()} />
        </SoloCerrar>
      ) : saldo.isError ? (
        <SoloCerrar onCerrar={cerrar}>
          <ErrorState error={saldo.error} title="No se pudo cargar el stock" onRetry={() => void saldo.refetch()} />
        </SoloCerrar>
      ) : productos.isError ? (
        <SoloCerrar onCerrar={cerrar}>
          <ErrorState
            error={productos.error}
            title="No se pudieron cargar los productos"
            onRetry={() => void productos.refetch()}
          />
        </SoloCerrar>
      ) : !producto.data || saldo.data === undefined || !productos.data ? (
        <CuerpoDialog>
          <Cargando etiqueta="Cargando…">
            <Esqueleto className="h-20 w-full" />
          </Cargando>
        </CuerpoDialog>
      ) : (
        <EditarProductoForm
          producto={producto.data}
          productos={productos.data.contenido}
          stock={saldo.data}
          // A failed refetch keeps the last balance, so `data` is only undefined before the first answer.
          refrescarStock={async () => (await saldo.refetch()).data ?? 0}
        />
      )}
    </Dialog>
  )
}
