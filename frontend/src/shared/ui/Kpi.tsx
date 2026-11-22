import type { ReactNode } from 'react'
import { MarcaEjemplo } from './MarcaEjemplo'

type Props = {
  etiqueta: string
  valor: string
  /** Decorative icon at the top right. */
  icono: ReactNode
  /** One line under the figure: a comparison or context, only real data. */
  detalle?: ReactNode
  /** TEMPORARY: the figure is a fixed example, not real data; shows "Datos de ejemplo". */
  ejemplo?: boolean
}

/** A KPI panel: quiet label, large tabular figure, one line of context. Compact on phones. */
export function Kpi({ etiqueta, valor, icono, detalle, ejemplo = false }: Props) {
  return (
    <div className="min-w-0 rounded-panel border border-line bg-panel p-3.5 sm:p-5">
      <div className="flex items-center justify-between gap-2">
        <p className="text-sm font-medium text-soft">{etiqueta}</p>
        <span className="grid size-8 shrink-0 place-items-center rounded-full bg-page text-soft max-sm:hidden">
          {icono}
        </span>
      </div>
      <p className="dinero mt-1 text-xl font-semibold tracking-tight break-words sm:mt-2 sm:text-3xl">{valor}</p>
      {detalle && <p className="mt-1 text-xs text-soft sm:text-sm">{detalle}</p>}
      {ejemplo && <MarcaEjemplo className="mt-2" />}
    </div>
  )
}

/** The grid every KPI row uses: 2 columns from phones, then `columnas` at xl. */
export function GrillaKpis({ children, columnas = 4 }: { children: ReactNode; columnas?: 3 | 4 }) {
  return (
    <div
      className={
        columnas === 4
          ? 'mb-5 grid grid-cols-2 gap-2.5 sm:mb-6 sm:gap-4 xl:grid-cols-4'
          : 'mb-5 grid grid-cols-2 gap-2.5 sm:mb-6 sm:gap-4 xl:grid-cols-3'
      }
    >
      {children}
    </div>
  )
}
