import type { ComponentProps } from 'react'
import { useId } from 'react'
import { formatPesos } from '../../shared/lib/dinero'
import { Select } from '../../shared/ui/Select'
import type { TarifaVista } from './catalogoApi'

type Props = Omit<ComponentProps<'select'>, 'value' | 'onChange'> & {
  /** Every tarifa; only the active ones are offered, plus the current one if it was deactivated. */
  tarifas: readonly TarifaVista[]
  value: number
  onChange: (tarifaId: number) => void
  hint?: string
}

/** "Tarifa" select for a product: Común first, each with its unit price. */
export function SelectorTarifa({ tarifas, value, onChange, hint, ...props }: Props) {
  const id = useId()
  const opciones = tarifas.filter((t) => t.activo || t.id === value)
  return (
    <div className="space-y-1">
      <label htmlFor={id} className="block text-sm font-semibold">
        Tarifa
      </label>
      <Select id={id} value={value} onChange={(e) => onChange(Number(e.target.value))} {...props}>
        {opciones.map((t) => (
          <option key={t.id} value={t.id}>
            {t.nombre} · {t.precioUnidad == null ? 'sin precio' : `${formatPesos(t.precioUnidad)} c/u`}
          </option>
        ))}
      </Select>
      {hint && <p className="text-sm text-soft">{hint}</p>}
    </div>
  )
}
