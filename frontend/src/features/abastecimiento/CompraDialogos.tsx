import { useLocation, useParams } from 'react-router'
import { ApiError } from '../../api/client'
import { formatPesos } from '../../shared/lib/dinero'
import { useCerrarModal } from '../../shared/lib/useCerrarModal'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { AccionesDialog, CuerpoDialog, Dialog, PieCerrar, PieDialog, TotalDialog } from '../../shared/ui/Dialog'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { IconoEditar, IconoInsumos } from '../../shared/ui/icons'
import type { CompraItem, UnidadCompra } from './abastecimientoApi'
import { CompraForm } from './CompraForm'
import type { LineaBorrador } from './CompraForm'
import { DatosCompra, ItemsCompra } from './DetalleCompra'
import { useCompra, useCorregirCompra, useInsumos, useRegistrarCompra } from './queries'

const LISTA = '/compras'

function Cargandose() {
  return (
    <CuerpoDialog>
      <Cargando etiqueta="Cargando…">
        <div className="space-y-3">
          <Esqueleto className="h-12 w-full" />
          <Esqueleto className="h-40 w-full" />
        </div>
      </Cargando>
    </CuerpoDialog>
  )
}

/** Route /compras/nueva: the purchases list with this dialog open on top. */
export function NuevaCompraDialogo() {
  const cerrar = useCerrarModal(LISTA)
  const insumos = useInsumos()
  const registrar = useRegistrarCompra()

  return (
    <Dialog titulo="Nueva compra" ancho="lg" onCerrar={cerrar}>
      {insumos.isPending ? (
        <Cargandose />
      ) : insumos.isError ? (
        <>
          <CuerpoDialog>
            <ErrorState error={insumos.error} title="No se pudieron cargar los insumos" onRetry={() => void insumos.refetch()} />
          </CuerpoDialog>
          <PieCerrar onCerrar={cerrar} />
        </>
      ) : insumos.data.length === 0 ? (
        <>
          <CuerpoDialog>
            <EmptyState
              title="Todavía no hay insumos"
              icon={<IconoInsumos className="size-7" />}
              action={
                <ButtonLink to="/insumos/nuevo" replace>
                  Crear insumo
                </ButtonLink>
              }
            />
          </CuerpoDialog>
          <PieCerrar onCerrar={cerrar} />
        </>
      ) : (
        <CompraForm
          insumos={insumos.data}
          textoGuardar="Guardar"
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

/** A 404 from GET /api/compras/{id}, or an id that is not a number. */
function noExiste(id: number, error: unknown): boolean {
  return !(Number.isInteger(id) && id > 0) || (error instanceof ApiError && error.status === 404)
}

function CompraInexistente({ onCerrar }: { onCerrar: () => void }) {
  return (
    <>
      <CuerpoDialog>
        <EmptyState title="Esa compra no existe" />
      </CuerpoDialog>
      <PieCerrar onCerrar={onCerrar} />
    </>
  )
}

/** Route /compras/:id: the purchase with its items, read-only, over the list. */
export function DetalleCompraDialogo() {
  const id = Number(useParams().id)
  const cerrar = useCerrarModal(LISTA)
  const location = useLocation()
  const compra = useCompra(id)
  const detalle = compra.data

  return (
    <Dialog titulo={detalle ? `Compra ${detalle.codigoVisible}` : 'Compra'} ancho="lg" onCerrar={cerrar}>
      {noExiste(id, compra.error) ? (
        <CompraInexistente onCerrar={cerrar} />
      ) : compra.isPending ? (
        <Cargandose />
      ) : compra.isError ? (
        <>
          <CuerpoDialog>
            <ErrorState error={compra.error} title="No se pudo cargar la compra" onRetry={() => void compra.refetch()} />
          </CuerpoDialog>
          <PieCerrar onCerrar={cerrar} />
        </>
      ) : (
        <>
          <CuerpoDialog className="space-y-4">
            <DatosCompra compra={compra.data} />
            <ItemsCompra compra={compra.data} />
          </CuerpoDialog>
          <PieDialog>
            <TotalDialog etiqueta="Total">
              {compra.data.anulada ? (
                <s className="text-soft">{formatPesos(compra.data.totalCentavos)}</s>
              ) : (
                formatPesos(compra.data.totalCentavos)
              )}
            </TotalDialog>
            <AccionesDialog>
              <Button variant="secondary" onClick={cerrar} data-autofocus>
                Cerrar
              </Button>
              {!compra.data.anulada && (
                // Replaces this entry: closing the edit dialog goes back to the list, not here.
                <ButtonLink
                  to={{ pathname: `/compras/${compra.data.id}/editar`, search: location.search }}
                  state={location.state}
                  replace
                >
                  <IconoEditar className="size-4" />
                  Editar
                </ButtonLink>
              )}
            </AccionesDialog>
          </PieDialog>
        </>
      )}
    </Dialog>
  )
}

/** Route /compras/:id/editar: the purchases list with this dialog open on top. */
export function EditarCompraDialogo() {
  const id = Number(useParams().id)
  const cerrar = useCerrarModal(LISTA)
  const compra = useCompra(id)
  // Every status: a supply deactivated after this purchase must still show its name in its item.
  const insumos = useInsumos('TODOS')
  const corregir = useCorregirCompra(id)

  const original = compra.data
  const titulo = original ? `Editar compra ${original.codigoVisible}` : 'Editar compra'
  const enLaCompra = new Set(original?.items.map((i) => i.insumoId))
  const ofrecidos = insumos.data?.filter((i) => i.activo || enLaCompra.has(i.id)) ?? []

  return (
    <Dialog
      titulo={titulo}
      // S14 of ajustes-pedidos: saving does not add a purchase, it replaces this one.
      descripcion={original && !original.anulada ? 'Reemplaza a la compra actual.' : undefined}
      ancho="lg"
      onCerrar={cerrar}
    >
      {noExiste(id, compra.error) ? (
        <CompraInexistente onCerrar={cerrar} />
      ) : compra.isPending || insumos.isPending ? (
        <Cargandose />
      ) : compra.isError || insumos.isError ? (
        <>
          <CuerpoDialog>
            <ErrorState
              error={compra.error ?? insumos.error}
              onRetry={() => {
                void compra.refetch()
                void insumos.refetch()
              }}
            />
          </CuerpoDialog>
          <PieCerrar onCerrar={cerrar} />
        </>
      ) : compra.data.anulada ? (
        <>
          <CuerpoDialog>
            <EmptyState title="Anulada: no se puede editar" />
          </CuerpoDialog>
          <PieCerrar onCerrar={cerrar} />
        </>
      ) : (
        <CompraForm
          insumos={ofrecidos}
          inicial={{
            fecha: compra.data.fecha,
            proveedor: compra.data.proveedor ?? '',
            lineas: compra.data.items.map(aItemBorrador),
          }}
          textoGuardar="Guardar cambios"
          guardando={corregir.isPending}
          error={corregir.error}
          onGuardar={corregir.mutateAsync}
        />
      )}
    </Dialog>
  )
}
