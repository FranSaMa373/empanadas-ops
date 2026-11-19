import { Button } from '../../shared/ui/Button'
import { Input } from '../../shared/ui/Input'
import { Select } from '../../shared/ui/Select'
import { Tooltip } from '../../shared/ui/Tooltip'
import { IconoQuitar } from '../../shared/ui/icons'
import type { UnidadBase } from '../abastecimiento/abastecimientoApi'
import { nombreUnidad } from '../abastecimiento/unidades'
import type { Operacion } from './stockApi'
import { formatStock } from './stockVista'

const MOTIVO_MAXIMO = 200

/** What "Nuevo movimiento" needs to know about a supply or an empanada. */
export type ItemMovimiento = {
  id: number
  nombre: string
  /** Null = an empanada: whole units. */
  unidad: UnidadBase | null
  /** An empanada without recipe cannot go up (the backend refuses): it is not offered for an Ingreso. */
  sinReceta: boolean
}

/** One line of the form, as typed. */
export type FilaMovimiento = {
  clave: number
  itemId: string
  cantidad: string
  motivo: string
  usarInsumos: boolean
  /** The balance shown when the item was chosen: what an Ajuste sends as `visto`. */
  visto: number
}

type Props = {
  fila: FilaMovimiento
  /** 0-based position, for the accessible names ("Insumo 2"). */
  indice: number
  /** Every item of the tab; the ones chosen on other lines are not offered. */
  items: ItemMovimiento[]
  /** Item ids (as strings) chosen on any line, this one included. */
  elegidos: Set<string>
  operacion: Operacion
  empanadas: boolean
  /** The line's validation message, once the person tried to save. */
  error: string | null
  /** False while it is the only line: a movement needs at least one. */
  puedeQuitar: boolean
  onCambiar: (cambios: Partial<FilaMovimiento>) => void
  onElegirItem: (itemId: string) => void
  onQuitar: () => void
}

/**
 * One item of "Nuevo movimiento": the item with the balance it has, the quantity (for an Ajuste,
 * the stock counted), a reason for Ingreso / Egreso and, for empanadas coming in, "Usar insumos
 * actuales" (unchecked by default).
 */
export function LineaMovimiento({
  fila,
  indice,
  items,
  elegidos,
  operacion,
  empanadas,
  error,
  puedeQuitar,
  onCambiar,
  onElegirItem,
  onQuitar,
}: Props) {
  const nombreItem = empanadas ? 'producto' : 'insumo'
  const ajuste = operacion === 'AJUSTE'
  const sinRecetaBloquea = empanadas && operacion === 'INGRESO'
  const item = items.find((i) => String(i.id) === fila.itemId)
  const unidad = item ? (item.unidad ? nombreUnidad[item.unidad] : 'u') : ''
  const nombreFila = item?.nombre ?? `${nombreItem} ${indice + 1}`

  return (
    <div className="space-y-2 rounded-control border border-line p-3">
      <div className="grid grid-cols-[1fr_auto] items-start gap-2 sm:grid-cols-[1fr_10rem_auto]">
        <div className="col-span-2 space-y-1 sm:col-span-1">
          <label htmlFor={`item-${fila.clave}`} className="sr-only">
            {empanadas ? 'Producto' : 'Insumo'} {indice + 1}
          </label>
          <Select id={`item-${fila.clave}`} value={fila.itemId} onChange={(e) => onElegirItem(e.target.value)}>
            <option value="">Elegí un {nombreItem}…</option>
            {items
              .filter((i) => String(i.id) === fila.itemId || !elegidos.has(String(i.id)))
              .map((i) => (
                // Shown but not choosable: the line explains why instead of the item vanishing.
                <option key={i.id} value={i.id} disabled={sinRecetaBloquea && i.sinReceta}>
                  {i.nombre}
                  {sinRecetaBloquea && i.sinReceta ? ' (sin receta)' : ''}
                </option>
              ))}
          </Select>
          {item && (
            <p className="text-sm text-soft">
              Hay <span className="dinero font-semibold text-ink">{formatStock(fila.visto, item.unidad)}</span>
            </p>
          )}
          {error && <p className="text-sm font-semibold text-danger">{error}</p>}
        </div>
        <div className="relative">
          <label htmlFor={`cantidad-${fila.clave}`} className="sr-only">
            {ajuste ? 'Stock contado' : 'Cantidad'} de {nombreFila}
          </label>
          <Input
            id={`cantidad-${fila.clave}`}
            inputMode={empanadas ? 'numeric' : 'decimal'}
            autoComplete="off"
            placeholder={ajuste ? 'Contado' : 'Cantidad'}
            value={fila.cantidad}
            onChange={(e) => onCambiar({ cantidad: e.target.value })}
            className="pr-9"
          />
          <span
            aria-hidden="true"
            className="pointer-events-none absolute top-1/2 right-3 -translate-y-1/2 text-sm text-soft"
          >
            {unidad}
          </span>
        </div>
        <Tooltip texto={puedeQuitar ? 'Quitar' : 'Hace falta al menos una línea'}>
          <Button
            variant="danger-quiet"
            icono
            aria-label={`Quitar ${nombreFila}`}
            disabled={!puedeQuitar}
            onClick={onQuitar}
          >
            <IconoQuitar className="size-4.5" />
          </Button>
        </Tooltip>
      </div>

      {!ajuste && (
        <div>
          <label htmlFor={`motivo-${fila.clave}`} className="sr-only">
            Motivo de {nombreFila} (opcional)
          </label>
          <Input
            id={`motivo-${fila.clave}`}
            maxLength={MOTIVO_MAXIMO}
            placeholder={operacion === 'INGRESO' ? 'Motivo (opcional)' : 'Motivo (opcional), ej: se echó a perder'}
            value={fila.motivo}
            onChange={(e) => onCambiar({ motivo: e.target.value })}
          />
        </div>
      )}

      {empanadas && operacion === 'INGRESO' && item && !item.sinReceta && (
        <div className="flex items-start gap-3">
          <input
            id={`usar-insumos-${fila.clave}`}
            type="checkbox"
            className="mt-0.5 size-5 shrink-0 cursor-pointer"
            checked={fila.usarInsumos}
            onChange={(e) => onCambiar({ usarInsumos: e.target.checked })}
          />
          <label htmlFor={`usar-insumos-${fila.clave}`} className="min-w-0 cursor-pointer text-base">
            <span className="block font-semibold">Usar insumos actuales</span>
            <span className="block text-sm text-soft">
              {fila.usarInsumos
                ? 'Descuenta de cada insumo lo que lleva la receta. Si alguno no alcanza, no se guarda nada.'
                : 'Sin el tilde, las empanadas entran sin descontar insumos.'}
            </span>
          </label>
        </div>
      )}
    </div>
  )
}
