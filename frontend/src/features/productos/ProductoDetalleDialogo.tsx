import { useLocation, useParams } from 'react-router'
import { cn } from '../../shared/lib/cn'
import { formatPesos } from '../../shared/lib/dinero'
import { mensajeDeError } from '../../shared/lib/errores'
import { formatInstante } from '../../shared/lib/fechas'
import { estadoModal, useCerrarModal } from '../../shared/lib/useCerrarModal'
import { Alert } from '../../shared/ui/Alert'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { CuerpoDialog, Dialog, PieDialog } from '../../shared/ui/Dialog'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Insignia } from '../../shared/ui/Insignia'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { Cabecera, CabeceraTabla, Celda, Fila, GrupoFilas, Tabla } from '../../shared/ui/Tabla'
import { IconoEditar, IconoMas, IconoProductos, IconoQuitar } from '../../shared/ui/icons'
import { formatCostoUnitario } from '../abastecimiento/unidades'
import { CostoProducto } from './CostoProducto'
import type { ProductoDetalle } from './productosApi'
import { formatCantidadBase, formatRinde, formatSinCompra } from './productosVista'
import { useProducto, useQuitarReceta } from './queries'

const LISTA = '/productos'

/** Route /productos/:id: the product's details (its recipe and cost) in a dialog over the list. */
export function ProductoDetalleDialogo() {
  const id = Number(useParams().id)
  const cerrar = useCerrarModal(LISTA)
  const producto = useProducto(id)
  const detalle = producto.data

  return (
    <Dialog
      titulo={detalle ? detalle.nombre : 'Producto'}
      descripcion={
        detalle
          ? detalle.recetaActualizadaEn
            ? `Receta actualizada ${formatInstante(detalle.recetaActualizadaEn)}.`
            : 'Todavía no tiene receta.'
          : undefined
      }
      ancho="lg"
      onCerrar={cerrar}
    >
      {!Number.isInteger(id) || id <= 0 ? (
        <SoloCerrar onCerrar={cerrar}>
          <EmptyState title="Ese producto no existe">Volvé a la lista y elegí otro.</EmptyState>
        </SoloCerrar>
      ) : producto.isError ? (
        <SoloCerrar onCerrar={cerrar}>
          <ErrorState error={producto.error} title="No se pudo cargar el producto" onRetry={() => void producto.refetch()} />
        </SoloCerrar>
      ) : !detalle ? (
        <CuerpoDialog>
          <Cargando etiqueta="Cargando producto…">
            <Esqueleto className="h-48 w-full" />
          </Cargando>
        </CuerpoDialog>
      ) : (
        <Detalle producto={detalle} onCerrar={cerrar} />
      )}
    </Dialog>
  )
}

function SoloCerrar({ onCerrar, children }: { onCerrar: () => void; children: React.ReactNode }) {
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

function Detalle({ producto, onCerrar }: { producto: ProductoDetalle; onCerrar: () => void }) {
  const location = useLocation()
  const quitar = useQuitarReceta(producto.id)
  const receta = producto.receta

  function handleQuitar() {
    const ok = window.confirm(
      `¿Quitar la receta de ${producto.nombre}?\nEl producto queda sin receta y sin costo hasta que cargues una nueva.`,
    )
    if (ok) quitar.mutate(producto.version)
  }

  // Pushed (not replaced): closing the editor comes back to these details.
  const editarReceta = producto.activo && (
    <ButtonLink to={{ pathname: `/productos/${producto.id}/receta`, search: location.search }} state={estadoModal}>
      {receta ? <IconoEditar className="size-4" /> : <IconoMas className="size-4" />}
      {receta ? 'Editar receta' : 'Agregar receta'}
    </ButtonLink>
  )

  return (
    <>
      <CuerpoDialog className="space-y-4">
        {!producto.activo && (
          <Alert>
            <Insignia tono="apagada">Inactivo</Insignia> Reactivalo desde la lista para cambiar su receta.
          </Alert>
        )}
        {quitar.isError && <Alert>{mensajeDeError(quitar.error)}</Alert>}

        {!receta ? (
          <EmptyState title="Sin receta" icon={<IconoProductos className="size-7" />}>
            Cargá lo que lleva una empanada (una tapa, 100 g de queso…) o una tanda entera y cuántas salen.
          </EmptyState>
        ) : (
          <>
            <p className="text-sm text-soft">Rinde {formatRinde(receta.rinde)}</p>
            <Tabla aria-label="Receta">
              <CabeceraTabla>
                <Fila>
                  <Cabecera>Ingrediente</Cabecera>
                  <Cabecera className="text-right">Cantidad{receta.rinde > 1 ? ' (por tanda)' : ''}</Cabecera>
                  <Cabecera className="text-right">Costo unitario</Cabecera>
                  <Cabecera className="text-right">Subtotal</Cabecera>
                </Fila>
              </CabeceraTabla>
              {receta.ingredientes.map((ingrediente) => {
                const costo =
                  ingrediente.costoUnitario == null
                    ? null
                    : formatCostoUnitario(ingrediente.costoUnitario, ingrediente.unidadBase)
                return (
                  <GrupoFilas key={ingrediente.insumoId} className={cn(!ingrediente.insumoActivo && 'bg-page')}>
                    <Fila>
                      <Celda etiqueta="Ingrediente" className="font-semibold">
                        <span className="inline-flex flex-wrap items-center gap-x-2 gap-y-1">
                          {ingrediente.nombre}
                          {!ingrediente.insumoActivo && <Insignia tono="aviso">Inactivo</Insignia>}
                        </span>
                      </Celda>
                      <Celda etiqueta="Cantidad" className="dinero sm:text-right">
                        {formatCantidadBase(ingrediente.cantidad, ingrediente.unidadBase)}
                      </Celda>
                      <Celda etiqueta="Costo unitario" className="sm:text-right">
                        {costo ? (
                          <>
                            <span className="dinero">{costo.principal}</span>
                            {costo.detalle && <span className="dinero block text-xs text-soft">{costo.detalle}</span>}
                          </>
                        ) : (
                          <span className="text-soft">Sin compra</span>
                        )}
                      </Celda>
                      <Celda etiqueta="Subtotal" className="dinero sm:text-right">
                        {ingrediente.subtotalCentavos == null ? '—' : formatPesos(ingrediente.subtotalCentavos)}
                      </Celda>
                    </Fila>
                  </GrupoFilas>
                )
              })}
            </Tabla>
            {receta.ingredientes.some((i) => !i.insumoActivo) && (
              <p className="text-sm text-soft">Un ingrediente inactivo hay que reemplazarlo al editar la receta.</p>
            )}
          </>
        )}
      </CuerpoDialog>

      <PieDialog>
        <div className="text-sm font-semibold">
          {receta ? (
            <p className="flex items-baseline gap-3">
              Costo por unidad
              <span className="text-3xl tracking-tight">
                <CostoProducto
                  estado={producto.estadoCosto}
                  costoCentavos={producto.costoCentavos}
                  insumosSinCosto={producto.insumosSinCosto}
                />
              </span>
            </p>
          ) : (
            <span />
          )}
          {producto.estadoCosto === 'INCOMPLETO' && (
            <p className="font-normal text-soft">{formatSinCompra(producto.insumosSinCosto)}: cargá una compra.</p>
          )}
        </div>
        <div className="flex flex-col-reverse gap-2 sm:flex-row">
          <Button variant="secondary" onClick={onCerrar} data-autofocus>
            Cerrar
          </Button>
          {receta && producto.activo && (
            <Button variant="danger-quiet" onClick={handleQuitar} disabled={quitar.isPending}>
              <IconoQuitar className="size-4" />
              {quitar.isPending ? 'Quitando…' : 'Quitar receta'}
            </Button>
          )}
          {editarReceta}
        </div>
      </PieDialog>
    </>
  )
}
