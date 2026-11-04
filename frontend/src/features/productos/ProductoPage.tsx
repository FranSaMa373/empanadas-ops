import { Link, Outlet, useParams } from 'react-router'
import { cn } from '../../shared/lib/cn'
import { mensajeDeError } from '../../shared/lib/errores'
import { formatInstante } from '../../shared/lib/fechas'
import { formatPesos } from '../../shared/lib/dinero'
import { estadoModal } from '../../shared/lib/useCerrarModal'
import { Alert } from '../../shared/ui/Alert'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Insignia } from '../../shared/ui/Insignia'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { Cabecera, CabeceraTabla, Celda, Fila, GrupoFilas, Tabla } from '../../shared/ui/Tabla'
import { IconoEditar, IconoMas, IconoProductos, IconoQuitar } from '../../shared/ui/icons'
import { formatCostoUnitario } from '../abastecimiento/unidades'
import { CostoProducto } from './CostoProducto'
import type { ProductoDetalle } from './productosApi'
import { formatCantidadBase, formatRinde, formatSinCompra } from './productosVista'
import { useProducto, useQuitarReceta } from './queries'

/** Route /productos/:id: the product with its recipe and cost; /receta opens the editor on top. */
export function ProductoPage() {
  const id = Number(useParams().id)
  const producto = useProducto(id)

  const volver = (
    <Link to="/productos" className="text-sm font-semibold underline-offset-2 hover:underline">
      ← Productos
    </Link>
  )

  if (!Number.isInteger(id) || id <= 0) {
    return <EmptyState title="Ese producto no existe" action={volver}>Volvé a la lista y elegí otro.</EmptyState>
  }
  if (producto.isPending) {
    return (
      <Cargando etiqueta="Cargando producto…">
        <Esqueleto className="h-64 w-full" />
      </Cargando>
    )
  }
  if (producto.isError) {
    return (
      <>
        <div className="mb-3">{volver}</div>
        <ErrorState error={producto.error} title="No se pudo cargar el producto" onRetry={() => void producto.refetch()} />
      </>
    )
  }

  return (
    <>
      <div className="mb-3">{volver}</div>
      <Detalle producto={producto.data} />
      {/* /productos/:id/receta renders the recipe editor here. */}
      <Outlet />
    </>
  )
}

function Detalle({ producto }: { producto: ProductoDetalle }) {
  const quitar = useQuitarReceta(producto.id)
  const receta = producto.receta

  function handleQuitar() {
    const ok = window.confirm(
      `¿Quitar la receta de ${producto.nombre}?\nEl producto queda sin receta y sin costo hasta que cargues una nueva.`,
    )
    if (ok) quitar.mutate(producto.version)
  }

  const editarReceta = producto.activo && (
    <ButtonLink to={`/productos/${producto.id}/receta`} state={estadoModal}>
      {receta ? <IconoEditar className="size-4" /> : <IconoMas className="size-4" />}
      {receta ? 'Editar receta' : 'Agregar receta'}
    </ButtonLink>
  )

  return (
    <>
      <PageHeader
        title={producto.nombre}
        description={
          producto.recetaActualizadaEn
            ? `Receta actualizada ${formatInstante(producto.recetaActualizadaEn)}`
            : 'Todavía no tiene receta.'
        }
        actions={
          <>
            {!producto.activo && <Insignia tono="apagada">Inactivo</Insignia>}
            {receta && producto.activo && (
              <Button variant="danger-quiet" onClick={handleQuitar} disabled={quitar.isPending}>
                <IconoQuitar className="size-4" />
                {quitar.isPending ? 'Quitando…' : 'Quitar receta'}
              </Button>
            )}
            {editarReceta}
          </>
        }
      />

      {!producto.activo && (
        <Alert className="mb-4">Este producto está inactivo: reactivalo desde la lista para cambiar su receta.</Alert>
      )}
      {quitar.isError && <Alert className="mb-4">{mensajeDeError(quitar.error)}</Alert>}

      {!receta ? (
        <EmptyState title="Sin receta" icon={<IconoProductos className="size-7" />} action={editarReceta || undefined}>
          Cargá lo que lleva una empanada (una tapa, 100 g de queso…) o una tanda entera y cuántas salen. Con eso se
          calcula el costo.
        </EmptyState>
      ) : (
        <>
          <ResumenCosto producto={producto} rinde={receta.rinde} />
          <Tabla aria-label="Ingredientes">
            <CabeceraTabla>
              <Fila>
                <Cabecera>Insumo</Cabecera>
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
                    <Celda etiqueta="Insumo" className="font-semibold">
                      <span className="inline-flex flex-wrap items-center gap-x-2 gap-y-1">
                        {ingrediente.nombre}
                        {!ingrediente.insumoActivo && <Insignia tono="aviso">Insumo inactivo</Insignia>}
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
            <p className="mt-3 text-sm text-soft">
              Un insumo inactivo no se puede volver a guardar en la receta: al editarla, reemplazalo por otro.
            </p>
          )}
        </>
      )}
    </>
  )
}

/** The cost per empanada, or why it cannot be stated yet. */
function ResumenCosto({ producto, rinde }: { producto: ProductoDetalle; rinde: number }) {
  return (
    <div className="mb-4 flex flex-col gap-1 rounded-panel border border-line bg-panel p-4 sm:flex-row sm:items-baseline sm:justify-between">
      <div>
        <p className="text-sm font-semibold text-soft">Costo por empanada (solo insumos)</p>
        <p className="text-sm text-soft">Rinde {formatRinde(rinde)}</p>
      </div>
      <div className="text-xl">
        <CostoProducto
          estado={producto.estadoCosto}
          costoCentavos={producto.costoCentavos}
          insumosSinCosto={producto.insumosSinCosto}
        />
        {producto.estadoCosto === 'INCOMPLETO' && (
          <p className="text-sm text-soft">
            {formatSinCompra(producto.insumosSinCosto)}: cargá una compra para calcularlo.
          </p>
        )}
      </div>
    </div>
  )
}
