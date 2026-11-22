import { estadoModal } from '../../shared/lib/useCerrarModal'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { Tooltip } from '../../shared/ui/Tooltip'
import { IconoAnular, IconoEditar, IconoEgresar, IconoIngresar, IconoOjo, IconoReactivar } from '../../shared/ui/icons'
import type { ProductoResumen } from './productosApi'

/** What deactivating or reactivating needs: a list row or the detail panel's product. */
export type ProductoAccionable = Pick<ProductoResumen, 'id' | 'nombre'>

/** What a row needs from the page: the URL search to keep, the pending action and the balances. */
export type Acciones = {
  search: string
  /** The product being deactivated or reactivated right now. */
  ocupadoId: number | undefined
  onDesactivar: (producto: ProductoAccionable) => void
  onReactivar: (producto: ProductoAccionable) => void
  /** The product's balance in empanadas; undefined while the balances load (or failed). */
  stockDe: (producto: ProductoResumen) => number | undefined
}

export type ListaProps = { lista: ProductoResumen[]; acciones: Acciones }

/**
 * Row actions as icon buttons, like Insumos: ver detalle, editar (name and the stock count),
 * ingresar stock, egresar, desactivar/reactivar. Without a recipe nothing can add stock (the
 * backend refuses), so "Ingresar stock" is disabled and its tooltip says why.
 */
export function AccionesProducto({
  producto,
  acciones,
  conVerDetalles = true,
}: {
  producto: ProductoResumen
  acciones: Acciones
  /** False in the table, where the product's name already opens its details. */
  conVerDetalles?: boolean
}) {
  const ocupado = acciones.ocupadoId === producto.id
  const sinReceta = producto.estadoCosto === 'SIN_RECETA'
  const sinStock = acciones.stockDe(producto) === 0
  return (
    <div className="flex gap-2 sm:justify-end sm:gap-1.5">
      {conVerDetalles && (
        <Tooltip texto="Ver detalles">
          <ButtonLink
            to={{ pathname: `/productos/${producto.id}`, search: acciones.search }}
            state={estadoModal}
            variant="secondary"
            icono
            aria-label={`Ver detalles de ${producto.nombre}`}
          >
            <IconoOjo className="size-4.5" />
          </ButtonLink>
        </Tooltip>
      )}
      <Tooltip texto="Editar">
        <ButtonLink
          to={{ pathname: `/productos/${producto.id}/editar`, search: acciones.search }}
          state={estadoModal}
          variant="secondary"
          icono
          aria-label={`Editar ${producto.nombre}`}
        >
          <IconoEditar className="size-4.5" />
        </ButtonLink>
      </Tooltip>
      {sinReceta ? (
        // aria-disabled, not disabled: it keeps focus so the tooltip can explain why.
        <Tooltip texto="Cargale una receta para ingresar stock">
          <Button
            variant="secondary"
            icono
            aria-disabled
            aria-label={`Ingresar stock de ${producto.nombre}: necesita una receta`}
          >
            <IconoIngresar className="size-4.5" />
          </Button>
        </Tooltip>
      ) : (
        <Tooltip texto="Ingresar stock">
          <ButtonLink
            to={{ pathname: `/productos/${producto.id}/ingresar`, search: acciones.search }}
            state={estadoModal}
            variant="secondary"
            icono
            aria-label={`Ingresar stock de ${producto.nombre}`}
          >
            <IconoIngresar className="size-4.5" />
          </ButtonLink>
        </Tooltip>
      )}
      {sinStock ? (
        <Tooltip texto="Sin stock para egresar">
          <Button variant="secondary" icono aria-disabled aria-label={`Egresar ${producto.nombre}: no hay stock`}>
            <IconoEgresar className="size-4.5" />
          </Button>
        </Tooltip>
      ) : (
        <Tooltip texto="Egresar">
          <ButtonLink
            to={{ pathname: `/productos/${producto.id}/egresar`, search: acciones.search }}
            state={estadoModal}
            variant="secondary"
            icono
            aria-label={`Egresar stock de ${producto.nombre}`}
          >
            <IconoEgresar className="size-4.5" />
          </ButtonLink>
        </Tooltip>
      )}
      {producto.activo ? (
        <Tooltip texto={ocupado ? 'Desactivando…' : 'Desactivar'}>
          <Button
            variant="danger-quiet"
            icono
            aria-label={ocupado ? `Desactivando producto ${producto.nombre}` : `Desactivar producto ${producto.nombre}`}
            onClick={() => acciones.onDesactivar(producto)}
            disabled={ocupado}
          >
            <IconoAnular className="size-4.5" />
          </Button>
        </Tooltip>
      ) : (
        <Tooltip texto={ocupado ? 'Reactivando…' : 'Reactivar'}>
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
  )
}
