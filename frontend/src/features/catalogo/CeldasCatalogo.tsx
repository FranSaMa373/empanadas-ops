import { cn } from '../../shared/lib/cn'
import { formatPesos } from '../../shared/lib/dinero'
import { Insignia } from '../../shared/ui/Insignia'
import { Tooltip } from '../../shared/ui/Tooltip'
import type { MargenCombo, MargenProducto } from './catalogoApi'

/** Pieces shared by the catalog's tables and phone lists. */

export function Inactiva({ children = 'Inactiva' }: { children?: string }) {
  return <Insignia tono="apagada">{children}</Insignia>
}

/** A price, or why there is none (only the seeded Común can lack one). */
export function Precio({ centavos }: { centavos?: number | null }) {
  return centavos == null ? (
    <span className="text-soft">Sin precio</span>
  ) : (
    <span className="dinero whitespace-nowrap">{formatPesos(centavos)}</span>
  )
}

/** A margin in pesos; a negative one (selling below cost) in danger red. */
function Monto({ centavos }: { centavos: number }) {
  return (
    <span className={cn('dinero font-semibold whitespace-nowrap', centavos < 0 && 'text-danger')}>
      {formatPesos(centavos)}
    </span>
  )
}

/**
 * The contribution margin of one format of a product. Never a number over a missing price or a
 * partial cost: it says what is missing instead.
 */
export function MargenDe({ producto, formato }: { producto: MargenProducto; formato: 'unidad' | 'docena' }) {
  if (producto.margen) return <Monto centavos={producto.margen[formato]} />
  if (producto.precioUnidad == null) return <span className="text-soft">Sin precio</span>
  if (producto.estadoCosto === 'SIN_RECETA') return <span className="text-soft">Sin receta</span>
  return (
    <Tooltip alinear="fin" texto="Algún insumo de la receta nunca se compró: cargá una compra para calcularlo">
      <span tabIndex={0} className="rounded-full">
        <Insignia tono="aviso">Incompleto</Insignia>
      </span>
    </Tooltip>
  )
}

/** The cost of one empanada, like in Productos: only a complete one is a number. */
export function CostoDe({ producto }: { producto: MargenProducto }) {
  if (producto.costoUnidad != null) return <span className="dinero whitespace-nowrap">{formatPesos(producto.costoUnidad)}</span>
  if (producto.estadoCosto === 'SIN_RECETA') return <span className="text-soft">Sin receta</span>
  return <Insignia tono="aviso">Incompleto</Insignia>
}

/**
 * A combo's margin before knowing its flavours: from all of them being the most expensive to make
 * to all being the cheapest. The real one will come from sales.
 */
export function RangoCombo({ margen }: { margen: MargenCombo | undefined }) {
  if (!margen) return <span className="text-soft">—</span>
  if (margen.rango) {
    const { minimo, maximo } = margen.rango
    return minimo === maximo ? (
      <Monto centavos={minimo} />
    ) : (
      <span className="whitespace-nowrap">
        <Monto centavos={minimo} /> <span className="text-soft">a</span> <Monto centavos={maximo} />
      </span>
    )
  }
  if (margen.productosAdmitidos === 0) return <span className="text-soft">Sin productos</span>
  return (
    <Tooltip
      alinear="fin"
      texto={`${margen.productosSinCosto} de ${margen.productosAdmitidos} productos que admite no tienen costo completo`}
    >
      <span tabIndex={0} className="rounded-full">
        <Insignia tono="aviso">Incompleto</Insignia>
      </span>
    </Tooltip>
  )
}
