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
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { IconoProductos } from '../../shared/ui/icons'
import { useDialogo } from '../../shared/ui/useDialogo'
import { useEgresarProducto, useSaldo } from '../stock/queries'
import { formatStock, parseStock } from '../stock/stockVista'
import { IngresarProductoForm } from './IngresarProductoForm'
import type { ProductoDetalle } from './productosApi'
import { useProducto } from './queries'

const LISTA = '/productos'
const MOTIVO_MAXIMO = 200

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

/** The product and its balance, loaded together; renders the form only when both are here. */
function useProductoConStock(id: number) {
  const producto = useProducto(id)
  const saldo = useSaldo('PRODUCTO', id)
  return { producto, saldo, stock: saldo.data }
}

type CargaProps = {
  id: number
  onCerrar: () => void
  hijo: (producto: ProductoDetalle, stock: number) => ReactNode
}

/** Loading, error and not-found states shared by both dialogs. */
function ConProductoYStock({ id, onCerrar, hijo }: CargaProps) {
  const { producto, saldo, stock } = useProductoConStock(id)
  if (!Number.isInteger(id) || id <= 0) {
    return (
      <SoloCerrar onCerrar={onCerrar}>
        <EmptyState title="Ese producto no existe">Volvé a la lista y elegí otro.</EmptyState>
      </SoloCerrar>
    )
  }
  if (producto.isError) {
    return (
      <SoloCerrar onCerrar={onCerrar}>
        <ErrorState error={producto.error} title="No se pudo cargar el producto" onRetry={() => void producto.refetch()} />
      </SoloCerrar>
    )
  }
  if (saldo.isError) {
    return (
      <SoloCerrar onCerrar={onCerrar}>
        <ErrorState error={saldo.error} title="No se pudo cargar el stock" onRetry={() => void saldo.refetch()} />
      </SoloCerrar>
    )
  }
  if (!producto.data || stock === undefined) {
    return (
      <CuerpoDialog>
        <Cargando etiqueta="Cargando…">
          <Esqueleto className="h-32 w-full" />
        </Cargando>
      </CuerpoDialog>
    )
  }
  return hijo(producto.data, stock)
}

/** Route /productos/:id/ingresar: empanadas made, with the "Usar insumos actuales" checkbox. */
export function IngresarProductoDialogo() {
  const id = Number(useParams().id)
  const cerrar = useCerrarModal(LISTA)
  const producto = useProducto(id)

  return (
    <Dialog
      titulo={producto.data ? `Ingresar ${producto.data.nombre}` : 'Ingresar stock'}
      descripcion="Empanadas listas para vender. Queda anotado en Movimientos."
      onCerrar={cerrar}
    >
      <ConProductoYStock
        id={id}
        onCerrar={cerrar}
        hijo={(detalle, stock) =>
          detalle.receta ? (
            <IngresarProductoForm producto={detalle} receta={detalle.receta} stock={stock} />
          ) : (
            // The list disables the action; this covers a typed URL or a recipe removed meanwhile.
            <SoloCerrar onCerrar={cerrar}>
              <EmptyState title="Sin receta" icon={<IconoProductos className="size-7" />}>
                No se puede agregar stock a un producto sin receta. Cargale la receta desde sus detalles y volvé a
                intentar.
              </EmptyState>
            </SoloCerrar>
          )
        }
      />
    </Dialog>
  )
}

/** Route /productos/:id/egresar: empanadas out (sold off the books, thrown away…). */
export function EgresarProductoDialogo() {
  const id = Number(useParams().id)
  const cerrar = useCerrarModal(LISTA)
  const producto = useProducto(id)

  return (
    <Dialog
      titulo={producto.data ? `Egresar ${producto.data.nombre}` : 'Egresar stock'}
      descripcion="Empanadas que salieron del stock. Queda anotado en Movimientos."
      onCerrar={cerrar}
    >
      <ConProductoYStock
        id={id}
        onCerrar={cerrar}
        hijo={(detalle, stock) => <EgresarForm producto={detalle} stock={stock} />}
      />
    </Dialog>
  )
}

/** Whole empanadas and an optional reason; if the stock does not cover it, the backend's 409 is shown as is. */
function EgresarForm({ producto, stock }: { producto: ProductoDetalle; stock: number }) {
  const { marcarSucio, solicitarCierre, cerrar } = useDialogo()
  const egresar = useEgresarProducto(producto.id)
  const [cantidadTexto, setCantidadTexto] = useState('')
  const [motivo, setMotivo] = useState('')
  const [errorCantidad, setErrorCantidad] = useState<string | null>(null)

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const cantidad = parseStock(cantidadTexto, { entera: true })
    if (cantidad == null) {
      setErrorCantidad('Escribí un número entero de empanadas, mayor a cero.')
      return
    }
    try {
      await egresar.mutateAsync({ cantidad, motivo: motivo.trim() || undefined })
      cerrar()
    } catch {
      // Rendered from egresar.error below.
    }
  }

  return (
    <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
      <CuerpoDialog className="space-y-4">
        <p className="text-base">
          Hay <span className="dinero font-semibold">{formatStock(stock, null)}</span>.
        </p>
        <Field
          label="Cantidad (empanadas)"
          required
          data-autofocus
          inputMode="numeric"
          autoComplete="off"
          placeholder="Ej: 12"
          value={cantidadTexto}
          error={errorCantidad ?? undefined}
          onChange={(e) => {
            marcarSucio()
            setErrorCantidad(null)
            setCantidadTexto(e.target.value)
          }}
        />
        <Field
          label="Motivo (opcional)"
          maxLength={MOTIVO_MAXIMO}
          placeholder="Ej: se quemaron"
          value={motivo}
          onChange={(e) => {
            marcarSucio()
            setMotivo(e.target.value)
          }}
        />
        {egresar.isError && <Alert>{mensajeDeError(egresar.error)}</Alert>}
      </CuerpoDialog>

      <PieDialog>
        <span />
        <div className="flex flex-col-reverse gap-2 sm:flex-row">
          <Button variant="secondary" onClick={solicitarCierre}>
            Cancelar
          </Button>
          <Button type="submit" disabled={egresar.isPending}>
            {egresar.isPending ? 'Egresando…' : 'Egresar'}
          </Button>
        </div>
      </PieDialog>
    </form>
  )
}
