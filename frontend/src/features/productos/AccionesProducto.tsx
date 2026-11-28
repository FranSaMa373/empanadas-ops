import { estadoModal } from '../../shared/lib/useCerrarModal'
import { AccionFila, AccionFilaLink, AccionesFila } from '../../shared/ui/AccionFila'
import { IconoAnular, IconoEditar, IconoEgresar, IconoIngresar, IconoOjo, IconoReactivar } from '../../shared/ui/icons'
import type { ProductoResumen } from './productosApi'

/** What deactivating or reactivating needs from a product. */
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
 * Row actions as quiet icon buttons (the shared AccionFila, like Insumos): ver detalle, editar
 * (name and the stock count), ingresar stock, egresar, then desactivar/reactivar. Without a recipe
 * nothing can add stock (the backend refuses), so "Ingresar stock" is disabled and its tooltip says why.
 */
export function AccionesProducto({ producto, acciones }: { producto: ProductoResumen; acciones: Acciones }) {
  const ocupado = acciones.ocupadoId === producto.id
  const sinReceta = producto.estadoCosto === 'SIN_RECETA'
  const sinStock = acciones.stockDe(producto) === 0
  const ruta = (sufijo: string) => ({ pathname: `/productos/${producto.id}${sufijo}`, search: acciones.search })
  return (
    <AccionesFila>
      <AccionFilaLink
        to={ruta('')}
        state={estadoModal}
        pista="Ver detalles"
        nombre={`Ver detalles de ${producto.nombre}`}
        icono={<IconoOjo className="size-4.5" />}
      />
      <AccionFilaLink
        to={ruta('/editar')}
        state={estadoModal}
        pista="Editar"
        nombre={`Editar ${producto.nombre}`}
        icono={<IconoEditar className="size-4.5" />}
      />
      {sinReceta ? (
        // aria-disabled, not disabled: it keeps focus so the tooltip can explain why.
        <AccionFila
          aria-disabled
          pista="Cargale una receta para ingresar stock"
          nombre={`Ingresar stock de ${producto.nombre}: necesita una receta`}
          icono={<IconoIngresar className="size-4.5" />}
        />
      ) : (
        <AccionFilaLink
          to={ruta('/ingresar')}
          state={estadoModal}
          pista="Ingresar stock"
          nombre={`Ingresar stock de ${producto.nombre}`}
          icono={<IconoIngresar className="size-4.5" />}
        />
      )}
      {sinStock ? (
        <AccionFila
          aria-disabled
          pista="Sin stock para egresar"
          nombre={`Egresar ${producto.nombre}: no hay stock`}
          icono={<IconoEgresar className="size-4.5" />}
        />
      ) : (
        <AccionFilaLink
          to={ruta('/egresar')}
          state={estadoModal}
          pista="Egresar"
          nombre={`Egresar stock de ${producto.nombre}`}
          icono={<IconoEgresar className="size-4.5" />}
        />
      )}
      {producto.activo ? (
        <AccionFila
          peligro
          pista={ocupado ? 'Desactivando…' : 'Desactivar'}
          nombre={ocupado ? `Desactivando producto ${producto.nombre}` : `Desactivar producto ${producto.nombre}`}
          icono={<IconoAnular className="size-4.5" />}
          onClick={() => acciones.onDesactivar(producto)}
          disabled={ocupado}
        />
      ) : (
        <AccionFila
          pista={ocupado ? 'Reactivando…' : 'Reactivar'}
          nombre={ocupado ? `Reactivando producto ${producto.nombre}` : `Reactivar producto ${producto.nombre}`}
          icono={<IconoReactivar className="size-4.5" />}
          onClick={() => acciones.onReactivar(producto)}
          disabled={ocupado}
        />
      )}
    </AccionesFila>
  )
}
