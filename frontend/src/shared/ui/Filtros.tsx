import type { ReactNode } from 'react'
import type { ColumnaOrden, Orden } from '../lib/orden'
import { Button } from './Button'
import { IconoFiltros } from './icons'
import { Select } from './Select'

type BotonProps = {
  abierto: boolean
  activos: number
  controla: string
  onClick: () => void
}

/** "Filtros" button: shows or hides the filter bar and counts the active filters. */
export function BotonFiltros({ abierto, activos, controla, onClick }: BotonProps) {
  return (
    <Button variant="secondary" aria-expanded={abierto} aria-controls={controla} onClick={onClick}>
      <IconoFiltros className="size-4.5" />
      Filtros
      {activos > 0 && (
        <span className="dinero grid min-w-5 place-items-center rounded-full bg-bordo px-1.5 text-xs text-white">
          {activos}
          <span className="sr-only"> {activos === 1 ? 'activo' : 'activos'}</span>
        </span>
      )}
    </Button>
  )
}

type PanelProps = { id: string; children: ReactNode }

/** The filter bar: a panel with the filter controls. */
export function PanelFiltros({ id, children }: PanelProps) {
  return (
    <section id={id} aria-label="Filtros" className="mb-4 rounded-panel border border-line bg-panel p-4 sm:mb-5 sm:p-5">
      {/* "Limpiar filtros" lives in the results summary below, visible even with this panel closed. */}
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">{children}</div>
    </section>
  )
}

type OrdenarPorProps<C extends string> = {
  id: string
  columnas: readonly ColumnaOrden<C>[]
  orden: Orden<C>
  onCambiar: (orden: Orden<C>) => void
}

/**
 * "Ordenar por", for phones only: below 640px the lists have no column headers,
 * so the same orders (and the same `orden` in the URL) are offered here.
 */
export function OrdenarPor<C extends string>({ id, columnas, orden, onCambiar }: OrdenarPorProps<C>) {
  return (
    <div className="space-y-1.5 sm:hidden">
      <label htmlFor={id} className="block text-sm font-semibold">
        Ordenar por
      </label>
      <Select
        id={id}
        value={`${orden.campo}:${orden.direccion}`}
        onChange={(e) => {
          const [campo, direccion] = e.target.value.split(':') as [C, 'asc' | 'desc']
          onCambiar({ campo, direccion })
        }}
      >
        {columnas.flatMap((columna) =>
          (['desc', 'asc'] as const).map((direccion) => (
            <option key={`${columna.campo}-${direccion}`} value={`${columna.campo}:${direccion}`}>
              {columna.etiqueta}: {columna[direccion]}
            </option>
          )),
        )}
      </Select>
    </div>
  )
}

type ResumenProps = { mostrando: number; total: number; unidad: [string, string]; onLimpiar: () => void }

/** "Mostrando 3 de 12 compras · Limpiar filtros": only rendered while filters are active. */
export function ResumenFiltrado({ mostrando, total, unidad, onLimpiar }: ResumenProps) {
  return (
    <p className="mb-3 flex flex-wrap items-center gap-x-3 text-sm text-soft">
      <span>
        Mostrando <span className="dinero font-semibold text-ink">{mostrando}</span> de{' '}
        <span className="dinero">{total}</span> {total === 1 ? unidad[0] : unidad[1]}
      </span>
      <Button variant="ghost" className="-my-1" onClick={onLimpiar}>
        Limpiar filtros
      </Button>
    </p>
  )
}

type ResumenTotalProps = { total: number; unidad: [string, string]; onLimpiar: () => void }

/**
 * "12 compras con estos filtros · Limpiar filtros": for lists filtered by the
 * server, where only the matching total is known. Only rendered while filters are active.
 */
export function ResumenFiltradoTotal({ total, unidad, onLimpiar }: ResumenTotalProps) {
  return (
    <p className="mb-3 flex flex-wrap items-center gap-x-3 text-sm text-soft">
      <span>
        <span className="dinero font-semibold text-ink">{total}</span> {total === 1 ? unidad[0] : unidad[1]} con estos
        filtros
      </span>
      <Button variant="ghost" className="-my-1" onClick={onLimpiar}>
        Limpiar filtros
      </Button>
    </p>
  )
}
