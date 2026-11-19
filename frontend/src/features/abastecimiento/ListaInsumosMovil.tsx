import { cn } from '../../shared/lib/cn'
import { ItemMovil, ListaMovil } from '../../shared/ui/ListaMovil'
import { AccionesInsumo, type ListaProps } from './AccionesInsumo'
import { CostoInsumo, DiaActualizado, Inactivo, StockInsumo } from './CeldasInsumo'

/** Below 640px: name and cost on one line; stock and "actualizado" on the second; then the actions. */
export function ListaInsumosMovil({ lista, nuevos, acciones }: ListaProps) {
  return (
    <ListaMovil aria-label="Insumos">
      {lista.map((insumo) => (
        <ItemMovil key={insumo.id} className={cn(!insumo.activo && 'bg-page text-soft')}>
          <div className="flex items-start justify-between gap-3">
            <p className="min-w-0 font-semibold break-words">
              {insumo.nombre} {!insumo.activo && <Inactivo />}
            </p>
            <div className="shrink-0 text-right">
              <CostoInsumo insumo={insumo} cambio={nuevos.has(insumo.id)} />
            </div>
          </div>
          <p className="mt-0.5 text-sm text-soft">
            <span className="dinero">Stock <StockInsumo insumo={insumo} acciones={acciones} /></span> ·{' '}
            <span className="dinero">
              {insumo.costoActualizadoEn ? (
                <>
                  Actualizado <DiaActualizado insumo={insumo} />
                </>
              ) : (
                'Sin compras'
              )}
            </span>
          </p>
          <div className="mt-2">
            <AccionesInsumo insumo={insumo} acciones={acciones} />
          </div>
        </ItemMovil>
      ))}
    </ListaMovil>
  )
}
