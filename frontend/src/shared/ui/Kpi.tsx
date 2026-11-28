import type { ReactNode } from 'react'
import { MarcaEjemplo } from './MarcaEjemplo'

type Props = {
  etiqueta: string
  valor: string
  /** Decorative icon, small and inline before the label. */
  icono: ReactNode
  /** One line under the figure: a comparison or context, only real data. */
  detalle?: ReactNode
  /** TEMPORARY: the figure is a fixed example, not real data; shows "Datos de ejemplo". */
  ejemplo?: boolean
}

/**
 * A compact figure tile: small icon and quiet label on one line, a 20px tabular figure,
 * one small line of context. About 70px tall; it never stretches to a taller neighbour.
 */
export function Kpi({ etiqueta, valor, icono, detalle, ejemplo = false }: Props) {
  return (
    <div className="min-w-0 self-start rounded-panel border border-line bg-panel px-3 py-1.5">
      <div className="flex items-center gap-1.5">
        <span aria-hidden="true" className="shrink-0 text-soft [&_svg]:size-3.5">
          {icono}
        </span>
        <p className="min-w-0 text-xs leading-tight font-medium text-soft">{etiqueta}</p>
      </div>
      <div className="mt-0.5 flex flex-wrap items-center justify-between gap-x-2">
        <p className="dinero min-w-0 text-[1.25rem] leading-tight font-semibold tracking-tight break-words">{valor}</p>
        {ejemplo && <MarcaEjemplo />}
      </div>
      {detalle && <p className="text-xs leading-snug text-soft">{detalle}</p>}
    </div>
  )
}

/** The grid every KPI row uses: 2 columns from phones, then `columnas` at xl. Tiles in a row share a height. */
export function GrillaKpis({ children, columnas = 4 }: { children: ReactNode; columnas?: 3 | 4 }) {
  return (
    <div
      className={
        columnas === 4
          ? 'mb-4 grid grid-cols-2 gap-2 *:self-stretch sm:gap-3 xl:grid-cols-4'
          : 'mb-4 grid grid-cols-2 gap-2 *:self-stretch sm:gap-3 xl:grid-cols-3'
      }
    >
      {children}
    </div>
  )
}
