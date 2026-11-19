import { cn } from '../../shared/lib/cn'
import { Button } from '../../shared/ui/Button'
import { Input } from '../../shared/ui/Input'
import { Select } from '../../shared/ui/Select'
import { Tooltip } from '../../shared/ui/Tooltip'
import { IconoQuitar } from '../../shared/ui/icons'
import type { Insumo, UnidadCompra } from './abastecimientoApi'
import type { LineaBorrador } from './CompraForm'
import { nombreUnidad, unidadesDeCompra } from './unidades'

/**
 * Item grid. Phones: Insumo on its own line, then Cantidad + Unidad, then Costo
 * with the remove button. From 640px: one line per item.
 */
export const columnasItem =
  'grid grid-cols-6 gap-x-2 gap-y-2 sm:grid-cols-[minmax(0,2fr)_minmax(0,1fr)_5.5rem_minmax(0,1.3fr)_2.25rem] sm:items-center'

type Props = {
  linea: LineaBorrador
  /** 0-based position: the item is called "Ítem {i + 1}". */
  i: number
  /** The supply chosen in this item, if any. */
  insumo: Insumo | undefined
  insumos: Insumo[]
  /** Supply ids (as strings) already used in some item: disabled in the others. */
  usados: Set<string>
  ultimoItem: boolean
  /** Id of the hidden "at least one item" hint. */
  idAyuda: string
  onElegirInsumo: (clave: number, insumoId: string) => void
  onActualizar: (clave: number, cambios: Partial<LineaBorrador>) => void
  onQuitar: (clave: number) => void
}

/** One item of CompraForm: insumo, cantidad, unidad, costo and the remove button. */
export function ItemCompraFila({
  linea,
  i,
  insumo,
  insumos,
  usados,
  ultimoItem,
  idAyuda,
  onElegirInsumo,
  onActualizar,
  onQuitar,
}: Props) {
  const unidades = insumo ? unidadesDeCompra[insumo.unidadBase] : []

  return (
    <fieldset className={cn(columnasItem, 'max-sm:py-3 max-sm:first:pt-0')}>
      <legend className="sr-only">Ítem {i + 1}</legend>

      <label className="col-span-6 space-y-1 sm:col-span-1 sm:space-y-0">
        <span className="block text-sm font-semibold sm:sr-only">Insumo</span>
        <Select value={linea.insumoId} onChange={(e) => onElegirInsumo(linea.clave, e.target.value)}>
          <option value="">Elegí…</option>
          {insumos.map((op) => (
            // Supplies already used in another item are disabled.
            <option
              key={op.id}
              value={op.id}
              disabled={op.id !== Number(linea.insumoId) && usados.has(String(op.id))}
            >
              {op.activo ? op.nombre : `${op.nombre} (inactivo)`}
            </option>
          ))}
        </Select>
      </label>

      <label className="col-span-3 space-y-1 sm:col-span-1 sm:space-y-0">
        <span className="block text-sm font-semibold sm:sr-only">Cantidad</span>
        <Input
          inputMode="decimal"
          placeholder="1,5"
          value={linea.cantidad}
          onChange={(e) => onActualizar(linea.clave, { cantidad: e.target.value })}
        />
      </label>

      <label className="col-span-3 space-y-1 sm:col-span-1 sm:space-y-0">
        <span className="block text-sm font-semibold sm:sr-only">Unidad</span>
        <Select
          value={linea.unidad}
          disabled={!insumo}
          onChange={(e) => onActualizar(linea.clave, { unidad: e.target.value as UnidadCompra })}
        >
          {!insumo && <option value="">—</option>}
          {unidades.map((u) => (
            <option key={u} value={u}>
              {nombreUnidad[u]}
            </option>
          ))}
        </Select>
      </label>

      <label className="col-span-5 space-y-1 sm:col-span-1 sm:space-y-0">
        <span className="block text-sm font-semibold sm:sr-only">Costo del ítem ($)</span>
        <Input
          inputMode="decimal"
          placeholder="10.000"
          value={linea.costo}
          onChange={(e) => onActualizar(linea.clave, { costo: e.target.value })}
        />
      </label>

      <div className="col-span-1 flex justify-end self-end">
        <Tooltip texto={ultimoItem ? 'Una compra necesita al menos un ítem' : 'Quitar ítem'} alinear="fin">
          {/* aria-disabled, not disabled: it keeps focus and the hint that explains why. */}
          <Button
            variant="ghost"
            icono
            className="text-soft hover:text-danger"
            aria-label={`Quitar ítem ${i + 1}`}
            aria-disabled={ultimoItem}
            aria-describedby={ultimoItem ? idAyuda : undefined}
            onClick={() => {
              if (ultimoItem) return
              onQuitar(linea.clave)
            }}
          >
            <IconoQuitar className="size-4.5" />
          </Button>
        </Tooltip>
      </div>
    </fieldset>
  )
}
