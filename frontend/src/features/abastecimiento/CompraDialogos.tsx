import type { ReactNode } from 'react'
import { useLocation, useParams } from 'react-router'
import { ApiError } from '../../api/client'
import { cn } from '../../shared/lib/cn'
import { formatPesos } from '../../shared/lib/dinero'
import { formatFecha, formatInstante } from '../../shared/lib/fechas'
import { useCerrarModal } from '../../shared/lib/useCerrarModal'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { CuerpoDialog, Dialog, PieDialog } from '../../shared/ui/Dialog'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Insignia } from '../../shared/ui/Insignia'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { Cabecera, CabeceraTabla, Celda, Fila, GrupoFilas } from '../../shared/ui/Tabla'
import { IconoEditar, IconoInsumos } from '../../shared/ui/icons'
import type { CompraDetalle, CompraItem, UnidadCompra } from './abastecimientoApi'
import { CompraForm } from './CompraForm'
import type { LineaBorrador } from './CompraForm'
import { nombreOrigen } from './comprasVista'
import { useCompra, useCorregirCompra, useInsumos, useRegistrarCompra } from './queries'
import { formatCantidad, formatCostoUnitario } from './unidades'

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
              icon={<IconoInsumos className="size-7" />}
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

/** A 404 from GET /api/compras/{id}, or an id that is not a number. */
function noExiste(id: number, error: unknown): boolean {
  return !(Number.isInteger(id) && id > 0) || (error instanceof ApiError && error.status === 404)
}

function CompraInexistente({ onCerrar }: { onCerrar: () => void }) {
  return (
    <>
      <CuerpoDialog>
        <EmptyState title="Esa compra no existe">Volvé a la lista y elegí otra compra.</EmptyState>
      </CuerpoDialog>
      <SoloCerrar onCerrar={onCerrar} />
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
    <Dialog
      titulo={detalle ? `Compra ${detalle.codigoVisible}` : 'Detalle de la compra'}
      descripcion={detalle ? `Del ${formatFecha(detalle.fecha)}${detalle.proveedor ? `, ${detalle.proveedor}` : ''}.` : undefined}
      ancho="lg"
      onCerrar={cerrar}
    >
      {noExiste(id, compra.error) ? (
        <CompraInexistente onCerrar={cerrar} />
      ) : compra.isPending ? (
        <Cargandose />
      ) : compra.isError ? (
        <>
          <CuerpoDialog>
            <ErrorState error={compra.error} title="No se pudo cargar la compra" onRetry={() => void compra.refetch()} />
          </CuerpoDialog>
          <SoloCerrar onCerrar={cerrar} />
        </>
      ) : (
        <>
          <CuerpoDialog className="space-y-5">
            <DatosCompra compra={compra.data} />
            <ItemsCompra compra={compra.data} />
          </CuerpoDialog>
          <PieDialog>
            <p className="flex items-baseline gap-3 text-sm font-semibold">
              Total
              <span className={cn('dinero text-3xl font-semibold tracking-tight', compra.data.anulada && 'text-soft line-through')}>
                {formatPesos(compra.data.totalCentavos)}
              </span>
            </p>
            <div className="flex flex-col-reverse gap-2 sm:flex-row">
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
            </div>
          </PieDialog>
        </>
      )}
    </Dialog>
  )
}

function DatosCompra({ compra }: { compra: CompraDetalle }) {
  return (
    <dl className="grid grid-cols-2 gap-x-4 gap-y-3 rounded-control bg-page p-3 sm:grid-cols-3 sm:gap-x-6">
      <Dato etiqueta="Fecha">
        <span className="dinero">{formatFecha(compra.fecha)}</span>
      </Dato>
      <Dato etiqueta="Proveedor">{compra.proveedor ?? <span className="text-soft">Sin proveedor</span>}</Dato>
      <Dato etiqueta="Estado">
        {compra.anulada ? <Insignia tono="apagada">Anulada</Insignia> : <Insignia tono="ok">Vigente</Insignia>}
      </Dato>
      <Dato etiqueta="Cargada el">
        <span className="dinero">{formatInstante(compra.cargadaEn)}</span>
      </Dato>
      <Dato etiqueta="Origen">{nombreOrigen(compra.origen)}</Dato>
    </dl>
  )
}

function Dato({ etiqueta, children }: { etiqueta: string; children: ReactNode }) {
  return (
    <div className="min-w-0">
      <dt className="text-xs font-semibold tracking-wider text-soft uppercase">{etiqueta}</dt>
      <dd className="mt-0.5 break-words">{children}</dd>
    </div>
  )
}

function ItemsCompra({ compra }: { compra: CompraDetalle }) {
  return (
    <section aria-labelledby="titulo-items-detalle">
      <h3 id="titulo-items-detalle" className="mb-1.5 text-lg font-semibold">
        {`Ítems de la compra (${compra.items.length})`}
      </h3>
      {/* The table primitives without their panel: a dialog is already a panel. Stacks below 640px. */}
      <table role="table" className="w-full border-collapse text-left text-base max-sm:block">
        <CabeceraTabla>
          <Fila>
            <Cabecera>Insumo</Cabecera>
            <Cabecera className="text-right">Cantidad</Cabecera>
            <Cabecera className="text-right">Costo del ítem</Cabecera>
            <Cabecera className="text-right">Costo unitario</Cabecera>
          </Fila>
        </CabeceraTabla>
        {compra.items.map((item) => {
          const unitario = item.costoUnitario == null ? null : formatCostoUnitario(item.costoUnitario, item.unidadBase)
          return (
            <GrupoFilas key={item.insumoId}>
              <Fila className="max-sm:px-0!">
                <Celda etiqueta="Insumo" className="font-medium break-words">
                  {item.insumoNombre}
                </Celda>
                <Celda etiqueta="Cantidad" className="dinero text-right whitespace-nowrap">
                  {formatCantidad(item.cantidad, item.unidadBase)}
                </Celda>
                <Celda etiqueta="Costo del ítem" className="dinero text-right font-semibold whitespace-nowrap">
                  {formatPesos(item.costoCentavos)}
                </Celda>
                <Celda etiqueta="Costo unitario" className="dinero text-right whitespace-nowrap">
                  {unitario ? (
                    <>
                      {unitario.principal}
                      {unitario.detalle && <span className="block text-xs text-soft">{unitario.detalle}</span>}
                    </>
                  ) : (
                    <span className="text-soft">—</span>
                  )}
                </Celda>
              </Fila>
            </GrupoFilas>
          )
        })}
      </table>
    </section>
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
      descripcion={original ? `Compra del ${formatFecha(original.fecha)}. Al guardar, los cambios reemplazan a la compra actual.` : undefined}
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
          <SoloCerrar onCerrar={cerrar} />
        </>
      ) : compra.data.anulada ? (
        <>
          <CuerpoDialog>
            <EmptyState title="Esta compra está anulada.">Una compra anulada no se puede editar.</EmptyState>
          </CuerpoDialog>
          <SoloCerrar onCerrar={cerrar} />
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
