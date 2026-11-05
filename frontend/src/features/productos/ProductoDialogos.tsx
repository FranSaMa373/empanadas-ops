import { useState } from 'react'
import type { FormEvent, ReactNode } from 'react'
import { useLocation, useNavigate, useParams } from 'react-router'
import { ApiError } from '../../api/client'
import { mensajeDeError } from '../../shared/lib/errores'
import { estadoModal, useCerrarModal } from '../../shared/lib/useCerrarModal'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { CuerpoDialog, Dialog, PieDialog } from '../../shared/ui/Dialog'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Field } from '../../shared/ui/Field'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { useDialogo } from '../../shared/ui/useDialogo'
import { cantidadDe, useAjustarProducto, useSaldos } from '../stock/queries'
import { formatStock, parseStock, stockParaEditar } from '../stock/stockVista'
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

/** Route /productos/:id/editar: rename and count the stock, from the list. */
export function EditarProductoDialogo() {
  const id = Number(useParams().id)
  const cerrar = useCerrarModal(LISTA)
  const producto = useProducto(id)
  // Asked on open (staleTime 0): the stock field starts from the current balance.
  const saldos = useSaldos('PRODUCTO', Number.isInteger(id) && id > 0 ? [id] : [])

  return (
    <Dialog titulo={producto.data ? `Editar ${producto.data.nombre}` : 'Editar producto'} onCerrar={cerrar}>
      {producto.isError || !Number.isInteger(id) ? (
        <SoloCerrar onCerrar={cerrar}>
          <ErrorState error={producto.error} title="No se pudo cargar el producto" onRetry={() => void producto.refetch()} />
        </SoloCerrar>
      ) : saldos.isError ? (
        <SoloCerrar onCerrar={cerrar}>
          <ErrorState error={saldos.error} title="No se pudo cargar el stock" onRetry={() => void saldos.refetch()} />
        </SoloCerrar>
      ) : !producto.data || !saldos.data ? (
        <CuerpoDialog>
          <Cargando etiqueta="Cargando…">
            <Esqueleto className="h-20 w-full" />
          </Cargando>
        </CuerpoDialog>
      ) : (
        <EditarProductoForm
          producto={producto.data}
          stock={cantidadDe(saldos.data, id)}
          refrescarStock={async () => cantidadDe((await saldos.refetch()).data, id)}
        />
      )}
    </Dialog>
  )
}

type EditarProps = {
  producto: ProductoDetalle
  /** The balance when the dialog opened, in empanadas. */
  stock: number
  /** Asks the balance again (after a 409) and returns it. */
  refrescarStock: () => Promise<number>
}

/**
 * Name and stock count, like a supply: a different number is sent with the balance seen when
 * the dialog opened, and the backend records the difference as an adjustment (409 if the
 * balance moved meanwhile). Without a recipe the count can only go down: the backend says so.
 */
function EditarProductoForm({ producto, stock, refrescarStock }: EditarProps) {
  const { marcarSucio, estaSucio, solicitarCierre, cerrar } = useDialogo()
  const renombrar = useRenombrarProducto(producto.id)
  const ajustar = useAjustarProducto(producto.id)
  const [nombre, setNombre] = useState(producto.nombre)
  // The balance the person is editing from; after a 409 it becomes the current one.
  const [visto, setVisto] = useState(stock)
  const [stockTexto, setStockTexto] = useState(() => stockParaEditar(stock))
  const [errorStock, setErrorStock] = useState<string | null>(null)

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!estaSucio()) {
      cerrar()
      return
    }
    const contado = parseStock(stockTexto, { entera: true, cero: true })
    if (contado == null) {
      setErrorStock('Escribí un número entero de empanadas, de 0 en adelante.')
      return
    }
    // Name first (its own PUT, with its version), then the stock. Once the name is saved the
    // detail is refreshed, so a retry after a stock error only resends what still differs.
    try {
      if (nombre.trim() !== producto.nombre) {
        await renombrar.mutateAsync({ nombre: nombre.trim(), version: producto.version })
      }
    } catch {
      return // Rendered below.
    }
    if (contado !== visto) {
      try {
        await ajustar.mutateAsync({ contado, visto })
      } catch (error) {
        // Rendered below. On a 409 the next try starts from the current balance.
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
        <Field
          label="Stock (empanadas)"
          inputMode="numeric"
          autoComplete="off"
          value={stockTexto}
          error={errorStock ?? undefined}
          hint={
            `Registrado: ${formatStock(visto, null)}. Si contaste otra cantidad, escribila: la diferencia queda anotada como un ajuste.` +
            (producto.receta ? '' : ' Sin receta solo se puede bajar.')
          }
          onChange={(e) => {
            marcarSucio()
            setErrorStock(null)
            setStockTexto(e.target.value)
          }}
        />
        {renombrar.isError && <Alert>{mensajeDeError(renombrar.error)}</Alert>}
        {ajustar.isError && <Alert>{mensajeDeError(ajustar.error)}</Alert>}
      </CuerpoDialog>
      <PieDialog>
        <span />
        <div className="flex flex-col-reverse gap-2 sm:flex-row">
          <Button variant="secondary" onClick={solicitarCierre}>
            Cancelar
          </Button>
          <Button type="submit" disabled={renombrar.isPending || ajustar.isPending}>
            {renombrar.isPending || ajustar.isPending ? 'Guardando…' : 'Guardar cambios'}
          </Button>
        </div>
      </PieDialog>
    </form>
  )
}
