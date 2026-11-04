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

/** A KPI panel: small caps label, tabular figure, one line of context. Compact on phones. */
export function Kpi({ etiqueta, valor, icono, detalle, ejemplo = false }: Props) {
  return (
    <div className="min-w-0 rounded-panel border border-line bg-panel p-3 sm:p-4">
      <div className="flex items-start justify-between gap-2">
        <p className="text-xs font-semibold tracking-wider text-soft uppercase">{etiqueta}</p>
        <span className="text-accent max-sm:hidden">{icono}</span>
      </div>
      <p className="dinero mt-1 text-xl font-semibold tracking-tight break-words sm:mt-1.5 sm:text-3xl">{valor}</p>
      {detalle && <p className="mt-0.5 text-xs text-soft sm:text-sm">{detalle}</p>}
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
          ? 'mb-4 grid grid-cols-2 gap-2 sm:mb-5 sm:gap-3 xl:grid-cols-4'
          : 'mb-4 grid grid-cols-2 gap-2 sm:mb-5 sm:gap-3 xl:grid-cols-3'
      }
    >
      {children}
    </div>
  )
}
