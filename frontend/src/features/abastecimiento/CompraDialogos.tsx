import { useParams } from 'react-router'
import { formatFecha } from '../../shared/lib/fechas'
import { useCerrarModal } from '../../shared/lib/useCerrarModal'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { CuerpoDialog, Dialog, PieDialog } from '../../shared/ui/Dialog'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { IconoInsumos } from '../../shared/ui/icons'
import type { CompraItem, UnidadCompra } from './abastecimientoApi'
import { CompraForm } from './CompraForm'
import type { LineaBorrador } from './CompraForm'
import { comprasVisibles, formatNumero } from './comprasVista'
import { useCompras, useCorregirCompra, useInsumos, useRegistrarCompra } from './queries'

const LISTA = '/compras'

function Cargandose() {
  return (
    <CuerpoDialog>
      <Cargando etiqueta="Cargando…">
        <div className="space-y-4">
          <Esqueleto className="h-12 w-full" />
          <Esqueleto className="h-40 w-full" />
        </div>
      </Cargando>
    </CuerpoDialog>
  )
}

/** Shown inside the dialog when there is nothing to edit or fill in. */
function SoloCerrar({ onCerrar }: { onCerrar: () => void }) {
  return (
    <PieDialog>
      <span />
      <Button variant="secondary" onClick={onCerrar}>
        Cerrar
      </Button>
    </PieDialog>
  )
}

/** Route /compras/nueva: the purchases list with this dialog open on top. */
export function NuevaCompraDialogo() {
  const cerrar = useCerrarModal(LISTA)
  const insumos = useInsumos()
  const registrar = useRegistrarCompra()

  return (
    <Dialog
      titulo="Nueva compra"
      descripcion="Copiá el ticket: un ítem por insumo, con el total que pagaste por ese ítem."
      ancho="lg"
      onCerrar={cerrar}
    >
      {insumos.isPending ? (
        <Cargandose />
      ) : insumos.isError ? (
        <>
          <CuerpoDialog>
            <ErrorState error={insumos.error} title="No se pudieron cargar los insumos" onRetry={() => void insumos.refetch()} />
          </CuerpoDialog>
          <SoloCerrar onCerrar={cerrar} />
        </>
      ) : insumos.data.length === 0 ? (
        <>
          <CuerpoDialog>
            <EmptyState
              title="Primero hace falta al menos un insumo"
              icon={<IconoInsumos className="size-8" />}
              action={
                <ButtonLink to="/insumos/nuevo" replace>
                  Crear un insumo
                </ButtonLink>
              }
            >
              Cada ítem del ticket se carga contra un insumo (harina, queso, aceite). Creá los que compraste y volvé acá.
            </EmptyState>
          </CuerpoDialog>
          <SoloCerrar onCerrar={cerrar} />
        </>
      ) : (
        <CompraForm
          insumos={insumos.data}
          textoGuardar="Guardar compra"
          guardando={registrar.isPending}
          error={registrar.error}
          onGuardar={registrar.mutateAsync}
        />
      )}
    </Dialog>
  )
}

const pesosEditables = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 2 })
const decimal = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 4, useGrouping: false })

/**
 * The API stores quantities in the base unit (1000 g). Show them the way they were
 * probably typed: whole kilos/liters back as kg/l, anything else in g/ml/u.
 */
function aItemBorrador(item: CompraItem): Omit<LineaBorrador, 'clave'> {
  let unidad: UnidadCompra = item.unidadBase
  let cantidad = item.cantidad
  if (item.unidadBase !== 'UNIDAD' && cantidad >= 1000 && cantidad % 1000 === 0) {
    unidad = item.unidadBase === 'GRAMO' ? 'KILOGRAMO' : 'LITRO'
    cantidad = cantidad / 1000
  }
  return {
    insumoId: String(item.insumoId),
    cantidad: decimal.format(cantidad),
    unidad,
    costo: pesosEditables.format(item.costoCentavos / 100),
  }
}

/** Route /compras/:id/editar: the purchases list with this dialog open on top. */
export function EditarCompraDialogo() {
  const id = Number(useParams().id)
  const cerrar = useCerrarModal(LISTA)
  const compras = useCompras()
  const insumos = useInsumos()
  const corregir = useCorregirCompra(id)

  const vista = compras.data ? comprasVisibles(compras.data).find((v) => v.compra.id === id) : undefined
  const original = vista?.compra
  const titulo = vista ? `Editar compra N.º ${formatNumero(vista.numero)}` : 'Editar compra'

  return (
    <Dialog
      titulo={titulo}
      descripcion={original ? `Compra del ${formatFecha(original.fecha)}. Al guardar, los cambios reemplazan a la compra actual.` : undefined}
      ancho="lg"
      onCerrar={cerrar}
    >
      {compras.isPending || insumos.isPending ? (
        <Cargandose />
      ) : compras.isError || insumos.isError ? (
        <>
          <CuerpoDialog>
            <ErrorState
              error={compras.error ?? insumos.error}
              onRetry={() => {
                void compras.refetch()
                void insumos.refetch()
              }}
            />
          </CuerpoDialog>
          <SoloCerrar onCerrar={cerrar} />
        </>
      ) : !original ? (
        <>
          <CuerpoDialog>
            <EmptyState title="Esa compra no existe.">Volvé a la lista y elegí la compra que querés editar.</EmptyState>
          </CuerpoDialog>
          <SoloCerrar onCerrar={cerrar} />
        </>
      ) : original.anulada ? (
        <>
          <CuerpoDialog>
            <EmptyState title="Esta compra está anulada.">Una compra anulada no se puede editar.</EmptyState>
          </CuerpoDialog>
          <SoloCerrar onCerrar={cerrar} />
        </>
      ) : (
        <CompraForm
          insumos={insumos.data}
          inicial={{ fecha: original.fecha, proveedor: original.proveedor ?? '', lineas: original.items.map(aItemBorrador) }}
          textoGuardar="Guardar cambios"
          guardando={corregir.isPending}
          error={corregir.error}
          onGuardar={corregir.mutateAsync}
        />
      )}
    </Dialog>
  )
}
