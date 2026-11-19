import { cn } from '../../shared/lib/cn'
import { ItemMovil, ListaMovil } from '../../shared/ui/ListaMovil'
import { AccionesProducto, type ListaProps } from './AccionesProducto'
import { Inactivo, StockProducto } from './CeldasProducto'
import { CostoProducto } from './CostoProducto'

/** Below 640px: name and cost on one line, the stock on the second, then the actions. */
export function ListaProductosMovil({ lista, acciones }: ListaProps) {
  return (
    <ListaMovil aria-label="Productos">
      {lista.map((producto) => (
        <ItemMovil key={producto.id} className={cn(!producto.activo && 'bg-page text-soft')}>
          <div className="flex items-start justify-between gap-3">
            <p className="min-w-0 font-semibold break-words">
              {producto.nombre} {!producto.activo && <Inactivo />}
            </p>
            <div className="shrink-0 text-right">
              <CostoProducto
                estado={producto.estadoCosto}
                costoCentavos={producto.costoCentavos}
                insumosSinCosto={producto.insumosSinCosto}
              />
            </div>
          </div>
          <p className="dinero mt-0.5 text-sm text-soft">Stock <StockProducto producto={producto} acciones={acciones} /></p>
          <div className="mt-2">
            <AccionesProducto producto={producto} acciones={acciones} />
          </div>
        </ItemMovil>
      ))}
    </ListaMovil>
  )
}
