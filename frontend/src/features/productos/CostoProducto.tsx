import { formatPesos } from '../../shared/lib/dinero'
import { Insignia } from '../../shared/ui/Insignia'
import { Tooltip } from '../../shared/ui/Tooltip'
import type { EstadoCosto } from './productosApi'
import { formatSinCompra } from './productosVista'

type Props = { estado: EstadoCosto; costoCentavos?: number | null; insumosSinCosto: number }

/**
 * Direct supplies cost of one empanada. Only a COMPLETO cost shows a number: a partial
 * sum would be lower than the real cost and look right, so INCOMPLETO says what is missing.
 */
export function CostoProducto({ estado, costoCentavos, insumosSinCosto }: Props) {
  if (estado === 'COMPLETO' && costoCentavos != null) {
    return <span className="dinero font-semibold whitespace-nowrap">{formatPesos(costoCentavos)}</span>
  }
  if (estado === 'INCOMPLETO') {
    return (
      <Tooltip alinear="fin" texto={`${formatSinCompra(insumosSinCosto)}: cargá una compra para calcularlo`}>
        <span tabIndex={0} className="rounded-full">
          <Insignia tono="aviso">Incompleto</Insignia>
        </span>
      </Tooltip>
    )
  }
  return <span className="text-soft">Sin receta</span>
}
