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

/** A KPI panel: small caps label, big tabular figure, one line of context. */
export function Kpi({ etiqueta, valor, icono, detalle, ejemplo = false }: Props) {
  return (
    <div className="rounded-panel border border-line bg-panel p-3 shadow-panel sm:p-4">
      <div className="flex items-start justify-between gap-3">
        <p className="text-xs font-semibold tracking-wider text-soft uppercase">{etiqueta}</p>
        <span className="text-accent">{icono}</span>
      </div>
      <p className="dinero mt-2 text-2xl font-semibold tracking-tight break-words sm:text-3xl">{valor}</p>
      {detalle && <p className="mt-1 text-xs text-soft">{detalle}</p>}
      {ejemplo && <MarcaEjemplo className="mt-2" />}
    </div>
  )
}

/** The grid every KPI row uses: 1 column on phones, 2 on small tablets, then `columnas`. */
export function GrillaKpis({ children, columnas = 4 }: { children: ReactNode; columnas?: 3 | 4 }) {
  return (
    <div
      className={
        columnas === 4
          ? 'mb-6 grid grid-cols-2 gap-3 sm:gap-4 xl:grid-cols-4'
          : 'mb-6 grid grid-cols-2 gap-3 sm:gap-4 xl:grid-cols-3'
      }
    >
      {children}
    </div>
  )
}
