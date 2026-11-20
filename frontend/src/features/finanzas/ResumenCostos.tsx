import { formatPesos } from '../../shared/lib/dinero'
import { Card } from '../../shared/ui/Card'
import { Kpi } from '../../shared/ui/Kpi'
import { IconoCalendario, IconoMoneda } from '../../shared/ui/icons'
import { etiquetaCategoria, type ResumenCostosFijos } from './finanzasApi'

function costos(n: number): string {
  return n === 1 ? '1 costo fijo' : `${n} costos fijos`
}

/** Active fixed costs per week and per month, then the same split by category. */
export function ResumenCostos({ resumen }: { resumen: ResumenCostosFijos }) {
  return (
    <div className="mb-4 grid grid-cols-2 gap-2 sm:mb-5 sm:gap-3 xl:grid-cols-4">
      <Kpi
        etiqueta="Por semana"
        valor={formatPesos(resumen.semanal)}
        icono={<IconoCalendario className="size-4.5" />}
        detalle={`${costos(resumen.cantidad)} activos`}
      />
      <Kpi
        etiqueta="Por mes"
        valor={formatPesos(resumen.mensual)}
        icono={<IconoMoneda className="size-4.5" />}
        detalle="Un mes son 4,33 semanas"
      />
      <Card className="col-span-2">
        <h2 className="text-xs font-semibold tracking-wider text-soft uppercase">Por categoría</h2>
        <ul className="mt-1 divide-y divide-line" aria-label="Costos fijos por categoría">
          {resumen.porCategoria.map((c) => (
            <li key={c.categoria} className="flex flex-wrap items-baseline justify-between gap-x-3 py-1.5">
              <span className="min-w-0">
                <span className="font-semibold">{etiquetaCategoria[c.categoria]}</span>{' '}
                <span className="text-sm text-soft">({c.cantidad})</span>
              </span>
              <span className="dinero text-sm whitespace-nowrap">
                {formatPesos(c.semanal)}
                <span className="text-soft"> /sem · </span>
                {formatPesos(c.mensual)}
                <span className="text-soft"> /mes</span>
              </span>
            </li>
          ))}
        </ul>
      </Card>
    </div>
  )
}
