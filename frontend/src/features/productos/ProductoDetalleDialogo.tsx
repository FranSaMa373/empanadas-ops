import { useLocation, useParams } from 'react-router'
import { cn } from '../../shared/lib/cn'
import { formatPesos } from '../../shared/lib/dinero'
import { mensajeDeError } from '../../shared/lib/errores'
import { formatInstante } from '../../shared/lib/fechas'
import { estadoModal, useCerrarModal } from '../../shared/lib/useCerrarModal'
import { AccionFila } from '../../shared/ui/AccionFila'
import { Alert } from '../../shared/ui/Alert'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { AccionesDialog, CuerpoDialog, Dialog, PieDialog, SoloCerrar, TituloSeccion, TotalDialog } from '../../shared/ui/Dialog'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Insignia } from '../../shared/ui/Insignia'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { Cabecera, CabeceraTabla, Celda, Fila, GrupoFilas, Tabla } from '../../shared/ui/Tabla'
import { IconoEditar, IconoMas, IconoProductos, IconoQuitar } from '../../shared/ui/icons'
import { formatCostoUnitario } from '../abastecimiento/unidades'
import { CostoProducto } from './CostoProducto'
import type { ProductoDetalle } from './productosApi'
import { formatCantidadBase, formatRinde } from './productosVista'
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
        detalle?.receta
          ? `Rinde ${formatRinde(detalle.receta.rinde)}${
              detalle.recetaActualizadaEn ? ` · actualizada ${formatInstante(detalle.recetaActualizadaEn)}` : ''
            }`
          : undefined
      }
      ancho="lg"
      onCerrar={cerrar}
    >
      {!Number.isInteger(id) || id <= 0 ? (
        <SoloCerrar onCerrar={cerrar}>
          <EmptyState title="Ese producto no existe" />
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

  return (
    <>
      <CuerpoDialog className="space-y-4">
        {!producto.activo && (
          <p className="flex flex-wrap items-center gap-2 text-sm text-soft">
            <Insignia tono="apagada">Inactivo</Insignia> Reactivalo para cambiar su receta.
          </p>
        )}
        {quitar.isError && <Alert>{mensajeDeError(quitar.error)}</Alert>}

        {!receta ? (
          <EmptyState title="Sin receta" icon={<IconoProductos className="size-7" />} />
        ) : (
          <section aria-labelledby="titulo-receta">
            <TituloSeccion
              id="titulo-receta"
              acciones={
                producto.activo && (
                  <AccionFila
                    peligro
                    alinear="fin"
                    pista={quitar.isPending ? 'Quitando…' : 'Quitar receta'}
                    nombre={`Quitar la receta de ${producto.nombre}`}
                    icono={<IconoQuitar className="size-4.5" />}
                    disabled={quitar.isPending}
                    onClick={handleQuitar}
                  />
                )
              }
            >
              Ingredientes ({receta.ingredientes.length})
            </TituloSeccion>
            <Tabla aria-labelledby="titulo-receta">
              <CabeceraTabla>
                <Fila>
                  <Cabecera lado="principal">Ingrediente</Cabecera>
                  <Cabecera>Cantidad</Cabecera>
                  <Cabecera>Costo unitario</Cabecera>
                  <Cabecera>Subtotal</Cabecera>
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
                      <Celda etiqueta="Ingrediente" lado="principal" className="font-medium">
                        <span className="inline-flex flex-wrap items-center gap-x-2 gap-y-1">
                          {ingrediente.nombre}
                          {!ingrediente.insumoActivo && <Insignia tono="aviso">Inactivo</Insignia>}
                        </span>
                      </Celda>
                      <Celda etiqueta="Cantidad" className="dinero">
                        {formatCantidadBase(ingrediente.cantidad, ingrediente.unidadBase)}
                      </Celda>
                      <Celda etiqueta="Costo unitario">
                        {costo ? (
                          <>
                            <span className="dinero">{costo.principal}</span>
                            {costo.detalle && <span className="dinero block text-xs text-soft">{costo.detalle}</span>}
                          </>
                        ) : (
                          <span className="text-soft">Sin compra</span>
                        )}
                      </Celda>
                      <Celda etiqueta="Subtotal" className="dinero">
                        {ingrediente.subtotalCentavos == null ? '—' : formatPesos(ingrediente.subtotalCentavos)}
                      </Celda>
                    </Fila>
                  </GrupoFilas>
                )
              })}
            </Tabla>
            {receta.ingredientes.some((i) => !i.insumoActivo) && (
              <p className="mt-2 text-sm text-soft">Reemplazá los inactivos al editar la receta.</p>
            )}
          </section>
        )}
      </CuerpoDialog>

      <PieDialog>
        {receta ? (
          <TotalDialog etiqueta="Costo unitario">
            <CostoProducto
              estado={producto.estadoCosto}
              costoCentavos={producto.costoCentavos}
              insumosSinCosto={producto.insumosSinCosto}
            />
          </TotalDialog>
        ) : (
          <span />
        )}
        <AccionesDialog>
          <Button variant="secondary" onClick={onCerrar} data-autofocus>
            Cerrar
          </Button>
          {producto.activo && (
            // Pushed (not replaced): closing the editor comes back to these details.
            <ButtonLink to={{ pathname: `/productos/${producto.id}/receta`, search: location.search }} state={estadoModal}>
              {receta ? <IconoEditar className="size-4" /> : <IconoMas className="size-4" />}
              {receta ? 'Editar receta' : 'Agregar receta'}
            </ButtonLink>
          )}
        </AccionesDialog>
      </PieDialog>
    </>
  )
}
