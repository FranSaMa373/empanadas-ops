import { formatPesos } from '../../shared/lib/dinero'
import { formatFecha } from '../../shared/lib/fechas'
import { cn } from '../../shared/lib/cn'
import { ItemMovil, ListaMovil } from '../../shared/ui/ListaMovil'
import { AccionesCompra, type ListaProps } from './AccionesCompra'
import { EstadoCompra } from './CeldasCompra'
import { formatCantidadItems } from './comprasVista'

/**
 * Below 640px: one compact row-card per purchase. Code and fecha with the total
 * on the first line, proveedor · ítems and the status on the second, then the
 * three icon actions (44px).
 */
export function ListaComprasMovil({ lista, ...acciones }: ListaProps) {
  return (
    <ListaMovil aria-label="Compras">
      {lista.map((compra) => (
        <ItemMovil key={compra.id} className={cn(compra.anulada && 'bg-page text-soft')}>
          <div className="flex items-baseline justify-between gap-3">
            <p className="dinero min-w-0">
              <span className="font-semibold">{compra.codigoVisible}</span>
              <span className="text-sm text-soft"> · {formatFecha(compra.fecha)}</span>
            </p>
            <p className={cn('dinero shrink-0 text-lg font-semibold', compra.anulada && 'line-through')}>
              {formatPesos(compra.totalCentavos)}
            </p>
          </div>
          <div className="mt-0.5 flex items-center justify-between gap-3">
            <p className="min-w-0 truncate text-sm text-soft">
              {compra.proveedor ?? 'Sin proveedor'} · <span className="dinero">{formatCantidadItems(compra.cantidadItems)}</span>
            </p>
            <EstadoCompra anulada={compra.anulada} />
          </div>
          <div className="mt-2">
            <AccionesCompra compra={compra} {...acciones} />
          </div>
        </ItemMovil>
      ))}
    </ListaMovil>
  )
}
