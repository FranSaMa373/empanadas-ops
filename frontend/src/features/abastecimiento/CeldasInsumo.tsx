import { formatDiaDeInstante } from '../../shared/lib/fechas'
import { cn } from '../../shared/lib/cn'
import { Insignia } from '../../shared/ui/Insignia'
import { formatStock } from '../stock/stockVista'
import type { Insumo } from './abastecimientoApi'
import type { Acciones } from './AccionesInsumo'
import { formatCostoUnitario } from './unidades'

/** Pieces shared by the desktop table (TablaInsumos) and the phone list (ListaInsumosMovil). */

export function Inactivo() {
  return <Insignia tono="apagada">Inactivo</Insignia>
}

/** The current cost (right-aligned), its per-g/ml detail and the "changed" cue. */
export function CostoInsumo({ insumo, cambio }: { insumo: Insumo; cambio: boolean }) {
  // The API sends null (not undefined) before the first purchase: `== null` covers both.
  const costo = insumo.costoUnitario == null ? null : formatCostoUnitario(insumo.costoUnitario, insumo.unidadBase)
  if (!costo) return <span className="text-soft">Sin costo todavía</span>
  return (
    <>
      <span
        className={cn('dinero inline-block rounded-sm font-semibold whitespace-nowrap', cambio && '-mr-1.5 bg-mark px-1.5')}
      >
        {costo.principal}
      </span>
      {costo.detalle && <span className="dinero block text-xs whitespace-nowrap text-soft">{costo.detalle}</span>}
      {cambio && <span className="block text-xs font-semibold">Cambió desde tu última visita</span>}
    </>
  )
}

/** The balance in kg / l / u; a dash while the balances load or if they failed (the Alert says why). */
export function StockInsumo({ insumo, acciones }: { insumo: Insumo; acciones: Acciones }) {
  const cantidad = acciones.stockDe(insumo)
  return cantidad === undefined ? '—' : formatStock(cantidad, insumo.unidadBase)
}

/** The day only; the time is in the supply's details. */
export function DiaActualizado({ insumo }: { insumo: Insumo }) {
  return insumo.costoActualizadoEn ? formatDiaDeInstante(insumo.costoActualizadoEn) : 'Sin compras'
}
