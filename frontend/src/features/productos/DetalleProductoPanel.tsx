import { useLocation } from 'react-router'
import { cn } from '../../shared/lib/cn'
import { formatPesos } from '../../shared/lib/dinero'
import { mensajeDeError } from '../../shared/lib/errores'
import { formatInstante } from '../../shared/lib/fechas'
import { estadoModal } from '../../shared/lib/useCerrarModal'
import { Alert } from '../../shared/ui/Alert'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Insignia } from '../../shared/ui/Insignia'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { Tooltip } from '../../shared/ui/Tooltip'
import {
  IconoEditar,
  IconoEgresar,
  IconoEncendido,
  IconoIngresar,
  IconoMas,
  IconoQuitar,
  IconoReactivar,
  IconoRenombrar,
} from '../../shared/ui/icons'
import { formatCostoUnitario } from '../abastecimiento/unidades'
import { useSaldo } from '../stock/queries'
import { formatStock } from '../stock/stockVista'
import type { Acciones } from './AccionesProducto'
import { EstadoProducto, NombreCorto } from './CeldasProducto'
import type { ProductoDetalle } from './productosApi'
import { formatCantidadBase, formatRinde, formatSinCompra } from './productosVista'
import { useProducto, useQuitarReceta } from './queries'

type Props = { id: number; acciones: Acciones }

/**
 * The selected product beside the list (from 1024px; below, /productos/:id opens the dialog).
 * Name, comanda tag and status, the actions as icons, the cost of one empanada and the recipe.
 * Only what GET /api/productos/{id} returns: no cost split nor price history (there is no source).
 */
export function DetalleProductoPanel({ id, acciones }: Props) {
  const producto = useProducto(id)
  const detalle = producto.data

  return (
    <aside
      aria-labelledby="detalle-producto-nombre"
      aria-busy={producto.isFetching && !detalle}
      className="sticky top-4 rounded-panel border border-line bg-panel p-5"
    >
      {producto.isError ? (
        <>
          <h2 id="detalle-producto-nombre" className="sr-only">
            Producto
          </h2>
          <ErrorState error={producto.error} title="No se pudo cargar el producto" onRetry={() => void producto.refetch()} />
        </>
      ) : !detalle ? (
        <Cargando etiqueta="Cargando producto…">
          <h2 id="detalle-producto-nombre" className="sr-only">
            Producto
          </h2>
          <Esqueleto className="h-7 w-2/3" />
          <Esqueleto className="mt-6 h-12 w-1/2" />
          <Esqueleto className="mt-6 h-48 w-full" />
        </Cargando>
      ) : (
        <Detalle producto={detalle} acciones={acciones} />
      )}
    </aside>
  )
}

function Detalle({ producto, acciones }: { producto: ProductoDetalle; acciones: Acciones }) {
  const { search } = useLocation()
  const quitar = useQuitarReceta(producto.id)
  const saldo = useSaldo('PRODUCTO', producto.id)
  const receta = producto.receta
  const ocupado = acciones.ocupadoId === producto.id
  const ruta = (accion: string) => ({ pathname: `/productos/${producto.id}/${accion}`, search })

  function handleQuitar() {
    const ok = window.confirm(
      `¿Quitar la receta de ${producto.nombre}?\nEl producto queda sin receta y sin costo hasta que cargues una nueva.`,
    )
    if (ok) quitar.mutate(producto.version)
  }

  // The batch's total only when every ingredient has a price: a partial sum would look right and be low.
  const subtotales = receta?.ingredientes.map((i) => i.subtotalCentavos) ?? []
  const totalTanda = subtotales.every((s) => s != null) ? subtotales.reduce<number>((a, s) => a + (s ?? 0), 0) : null

  return (
    <>
      <div className="flex items-start gap-3">
        <div className="min-w-0 flex-1">
          <h2 id="detalle-producto-nombre" className="text-lg leading-snug font-semibold tracking-tight break-words">
            {producto.nombre}
          </h2>
          <p className="mt-1.5 flex flex-wrap items-center gap-2 text-sm text-soft">
            En la comanda <NombreCorto nombreCorto={producto.nombreCorto} />
            <EstadoProducto activo={producto.activo} />
          </p>
        </div>
        <div className="flex shrink-0 gap-1.5">
          {producto.activo &&
            (receta ? (
              <Tooltip texto="Editar receta" alinear="fin">
                <ButtonLink to={ruta('receta')} state={estadoModal} variant="secondary" icono aria-label={`Editar receta de ${producto.nombre}`}>
                  <IconoEditar className="size-4.5" />
                </ButtonLink>
              </Tooltip>
            ) : (
              <Tooltip texto="Agregar receta" alinear="fin">
                <ButtonLink to={ruta('receta')} state={estadoModal} variant="secondary" icono aria-label={`Agregar receta a ${producto.nombre}`}>
                  <IconoMas className="size-4.5" />
                </ButtonLink>
              </Tooltip>
            ))}
          <Tooltip texto="Renombrar" alinear="fin">
            <ButtonLink to={ruta('editar')} state={estadoModal} variant="secondary" icono aria-label={`Renombrar ${producto.nombre}`}>
              <IconoRenombrar className="size-4.5" />
            </ButtonLink>
          </Tooltip>
          {producto.activo ? (
            <Tooltip texto={ocupado ? 'Desactivando…' : 'Desactivar'} alinear="fin">
              <Button
                variant="danger-quiet"
                icono
                aria-label={ocupado ? `Desactivando producto ${producto.nombre}` : `Desactivar producto ${producto.nombre}`}
                onClick={() => acciones.onDesactivar(producto)}
                disabled={ocupado}
              >
                <IconoEncendido className="size-4.5" />
              </Button>
            </Tooltip>
          ) : (
            <Tooltip texto={ocupado ? 'Reactivando…' : 'Reactivar'} alinear="fin">
              <Button
                variant="secondary"
                icono
                aria-label={ocupado ? `Reactivando producto ${producto.nombre}` : `Reactivar producto ${producto.nombre}`}
                onClick={() => acciones.onReactivar(producto)}
                disabled={ocupado}
              >
                <IconoReactivar className="size-4.5" />
              </Button>
            </Tooltip>
          )}
        </div>
      </div>

      <div className="mt-5 border-t border-line pt-4">
        <p className="text-sm text-soft">Costo de receta</p>
        {producto.estadoCosto === 'COMPLETO' && producto.costoCentavos != null ? (
          <p className="mt-0.5 text-3xl leading-tight font-semibold tracking-tight">
            <span className="dinero">{formatPesos(producto.costoCentavos)}</span>{' '}
            <small className="text-sm font-medium tracking-normal text-soft">por empanada</small>
          </p>
        ) : producto.estadoCosto === 'INCOMPLETO' ? (
          <p className="mt-1.5 flex flex-wrap items-center gap-2 text-sm text-soft">
            <Insignia tono="aviso">Incompleto</Insignia>
            {formatSinCompra(producto.insumosSinCosto)}: cargá una compra.
          </p>
        ) : (
          <p className="mt-0.5 text-sm text-soft">Sin receta: cargale lo que lleva para ver cuánto cuesta.</p>
        )}
        {producto.recetaActualizadaEn && (
          <p className="mt-1 text-sm text-soft">Receta actualizada {formatInstante(producto.recetaActualizadaEn)}</p>
        )}
      </div>

      <div className="mt-4 flex items-center gap-2 border-t border-line pt-3">
        <p className="mr-auto text-sm text-soft">
          Stock{' '}
          <span className="dinero font-semibold text-ink">
            {saldo.data === undefined ? '—' : `${formatStock(saldo.data, null)}`}
          </span>
        </p>
        {receta ? (
          <Tooltip texto="Ingresar stock" alinear="fin">
            <ButtonLink to={ruta('ingresar')} state={estadoModal} variant="ghost" icono aria-label={`Ingresar stock de ${producto.nombre}`}>
              <IconoIngresar className="size-4.5" />
            </ButtonLink>
          </Tooltip>
        ) : (
          <Tooltip texto="Cargale una receta para ingresar stock" alinear="fin">
            <Button variant="ghost" icono aria-disabled aria-label={`Ingresar stock de ${producto.nombre}: necesita una receta`}>
              <IconoIngresar className="size-4.5" />
            </Button>
          </Tooltip>
        )}
        {saldo.data === 0 ? (
          <Tooltip texto="Sin stock para egresar" alinear="fin">
            <Button variant="ghost" icono aria-disabled aria-label={`Egresar ${producto.nombre}: no hay stock`}>
              <IconoEgresar className="size-4.5" />
            </Button>
          </Tooltip>
        ) : (
          <Tooltip texto="Egresar" alinear="fin">
            <ButtonLink to={ruta('egresar')} state={estadoModal} variant="ghost" icono aria-label={`Egresar stock de ${producto.nombre}`}>
              <IconoEgresar className="size-4.5" />
            </ButtonLink>
          </Tooltip>
        )}
      </div>

      {!producto.activo && <p className="mt-4 text-sm text-soft">Está inactivo: reactivalo para cambiar su receta.</p>}
      {quitar.isError && <Alert className="mt-4">{mensajeDeError(quitar.error)}</Alert>}

      {receta && (
        <>
          <div className="mt-5 mb-1 flex items-baseline justify-between gap-3">
            <h3 className="text-sm font-semibold">Receta</h3>
            <span className="text-sm text-soft">Rinde {formatRinde(receta.rinde)}</span>
          </div>
          <table className="w-full border-collapse text-sm">
            <caption className="sr-only">
              Receta de {producto.nombre}
              {receta.rinde > 1 ? ', cantidades por tanda' : ''}
            </caption>
            <thead>
              <tr className="border-b border-line text-xs font-semibold text-soft">
                <th scope="col" className="py-2 text-left font-semibold">Insumo</th>
                <th scope="col" className="py-2 pl-3 text-right font-semibold">Cantidad</th>
                <th scope="col" className="py-2 pl-3 text-right font-semibold">Precio</th>
                <th scope="col" className="py-2 pl-3 text-right font-semibold">Costo</th>
              </tr>
            </thead>
            <tbody>
              {receta.ingredientes.map((ingrediente) => {
                const precio =
                  ingrediente.costoUnitario == null
                    ? null
                    : formatCostoUnitario(ingrediente.costoUnitario, ingrediente.unidadBase).principal
                return (
                  <tr key={ingrediente.insumoId} className={cn('border-b border-line', !ingrediente.insumoActivo && 'bg-page')}>
                    <td className="py-2 pr-1">
                      <span className="inline-flex flex-wrap items-center gap-x-2 gap-y-1">
                        {ingrediente.nombre}
                        {!ingrediente.insumoActivo && <Insignia tono="aviso">Inactivo</Insignia>}
                      </span>
                    </td>
                    <td className="dinero py-2 pl-3 text-right whitespace-nowrap">
                      {formatCantidadBase(ingrediente.cantidad, ingrediente.unidadBase)}
                    </td>
                    <td className="dinero py-2 pl-3 text-right whitespace-nowrap text-soft">{precio ?? 'Sin compra'}</td>
                    <td className="dinero py-2 pl-3 text-right whitespace-nowrap">
                      {ingrediente.subtotalCentavos == null ? '—' : formatPesos(ingrediente.subtotalCentavos)}
                    </td>
                  </tr>
                )
              })}
            </tbody>
            <tfoot>
              <tr className="font-semibold">
                <td colSpan={3} className="pt-3">
                  {receta.rinde > 1 ? 'Total de la tanda' : 'Total'}
                </td>
                <td className="dinero pt-3 text-right whitespace-nowrap">{totalTanda == null ? '—' : formatPesos(totalTanda)}</td>
              </tr>
            </tfoot>
          </table>
          {receta.ingredientes.some((i) => !i.insumoActivo) && (
            <p className="mt-2 text-xs text-soft">Un ingrediente inactivo hay que reemplazarlo al editar la receta.</p>
          )}
          {producto.activo && (
            <div className="mt-4 flex justify-end">
              <Button variant="danger-quiet" onClick={handleQuitar} disabled={quitar.isPending}>
                <IconoQuitar className="size-4" />
                {quitar.isPending ? 'Quitando…' : 'Quitar receta'}
              </Button>
            </div>
          )}
        </>
      )}
    </>
  )
}
