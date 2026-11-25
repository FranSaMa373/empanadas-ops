import { formatPesos } from '../../shared/lib/dinero'
import { Kpi } from '../../shared/ui/Kpi'
import { IconoCalendario, IconoMoneda } from '../../shared/ui/icons'
import { etiquetaCategoria, type ResumenCostosFijos } from './finanzasApi'

function costos(n: number): string {
  return n === 1 ? '1 activo' : `${n} activos`
}

/**
 * Active fixed costs per week and per month, then the same split by category: a compact tile
 * (KPI padding, two columns of short rows) that does not outgrow the figures next to it.
 */
export function ResumenCostos({ resumen }: { resumen: ResumenCostosFijos }) {
  return (
    <div className="mb-4 grid grid-cols-2 items-start gap-2 sm:gap-3 xl:grid-cols-4">
      <Kpi
        etiqueta="Por semana"
        valor={formatPesos(resumen.semanal)}
        icono={<IconoCalendario className="size-4.5" />}
        detalle={costos(resumen.cantidad)}
      />
      <Kpi etiqueta="Por mes" valor={formatPesos(resumen.mensual)} icono={<IconoMoneda className="size-4.5" />} />
      <section
        aria-labelledby="titulo-por-categoria"
        className="col-span-2 min-w-0 rounded-panel border border-line bg-panel px-3 py-1.5"
      >
        <h2 id="titulo-por-categoria" className="text-xs leading-tight font-medium text-soft">
          Por categoría
        </h2>
        <ul className="mt-0.5 grid gap-x-5 sm:grid-cols-2" aria-label="Costos fijos por categoría">
          {resumen.porCategoria.map((c) => (
            <li key={c.categoria} className="flex items-baseline justify-between gap-x-2 py-px text-sm">
              <span className="min-w-0 truncate">
                <span className="font-medium">{etiquetaCategoria[c.categoria]}</span>{' '}
                <span className="text-xs text-soft">({c.cantidad})</span>
              </span>
              <span className="dinero whitespace-nowrap">
                {formatPesos(c.mensual)}
                <span className="text-xs text-soft">/mes</span>
              </span>
            </li>
          ))}
        </ul>
      </section>
    </div>
  )
}
