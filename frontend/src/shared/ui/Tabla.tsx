import type { ComponentProps } from 'react'
import { cn } from '../lib/cn'
import type { Direccion } from '../lib/orden'
import { IconoBaja, IconoOrdenable, IconoSube } from './icons'

/*
 * Table primitives. From 640px up they are a real table. Lists with their own
 * phone layout (Compras, Insumos) hide the table below 640px with `soloEscritorio`
 * and render a <ListaMovil> instead; otherwise (the items of a purchase detail)
 * each row becomes a stacked block, label on the left, value on the right, so
 * nothing scrolls sideways. Explicit roles keep the table semantics when CSS
 * changes the display of the elements.
 *
 * Adding a column (e.g. "Stock" in supplies) is one <Cabecera> plus one <Celda>.
 * A column that sorts the list uses <CabeceraOrdenable> instead of <Cabecera>.
 *
 * Column layout, the same in every table:
 * - Identity on the left: at most the code and the name (`lado="identidad"`). The name is
 *   `lado="principal"`: it takes all the free width, so the rest packs to the right.
 * - Everything else is right-aligned (the default), ordered from the right edge inwards:
 *   actions, status, dates, money, then other data (unit, ingredients, items).
 */

/** Where a column sits: identity columns on the left, the rest packed to the right. */
export type Lado = 'identidad' | 'principal' | 'derecha'

function claseLado(lado: Lado): string {
  if (lado === 'principal') return 'sm:w-full sm:text-left'
  if (lado === 'identidad') return 'sm:text-left'
  return 'sm:text-right'
}

type TablaProps = ComponentProps<'table'> & {
  /** Hidden below 640px: the screen renders its own phone list. */
  soloEscritorio?: boolean
}

export function Tabla({ className, soloEscritorio = false, ...props }: TablaProps) {
  return (
    // overflow-x-auto, not hidden: when the columns do not fit (a narrow window, long values) the
    // table scrolls inside its panel instead of cutting the columns on the right.
    <div className={cn('overflow-x-auto rounded-panel border border-line bg-panel', soloEscritorio && 'max-sm:hidden')}>
      <table
        role="table"
        className={cn(
          'w-full border-collapse text-left text-base max-sm:block',
          // A sortable right-aligned last column hangs its arrow past the label (see CabeceraOrdenable):
          // the whole column gets room for it, so the arrow is not cut and labels still line up with values.
          'sm:[&:has(th:last-child[aria-sort])_:is(th,td):last-child]:pr-7',
          className,
        )}
        {...props}
      />
    </div>
  )
}

export function CabeceraTabla({ className, ...props }: ComponentProps<'thead'>) {
  return <thead role="rowgroup" className={cn('max-sm:sr-only', className)} {...props} />
}

/** One row group per record. */
export function GrupoFilas({ className, ...props }: ComponentProps<'tbody'>) {
  return (
    <tbody
      role="rowgroup"
      className={cn('border-t border-line transition-colors duration-150 max-sm:block sm:hover:bg-wash/45 [thead+&]:border-t-0', className)}
      {...props}
    />
  )
}

export function Fila({ className, ...props }: ComponentProps<'tr'>) {
  return <tr role="row" className={cn('max-sm:block max-sm:px-3 max-sm:py-2.5', className)} {...props} />
}

type CabeceraProps = ComponentProps<'th'> & { lado?: Lado }

export function Cabecera({ lado = 'derecha', className, ...props }: CabeceraProps) {
  return (
    <th
      role="columnheader"
      scope="col"
      className={cn(
        'border-b border-line bg-pastel px-3 py-2 text-xs font-semibold tracking-wider whitespace-nowrap text-soft uppercase',
        claseLado(lado),
        className,
      )}
      {...props}
    />
  )
}

type CabeceraOrdenableProps = Omit<CabeceraProps, 'onClick'> & {
  /** How this column sorts the list right now; null when another column does. */
  direccion: Direccion | null
  onOrdenar: () => void
}

/**
 * A header that sorts the list: the label and an arrow after it form one button. In right-aligned
 * columns the arrow hangs into the gap between columns, so labels still line up with values.
 * The column that sorts shows ↓ ("de mayor a menor") or ↑; the others a neutral
 * double chevron. `aria-sort` on the cell tells assistive tech the current order.
 */
export function CabeceraOrdenable({ direccion, onOrdenar, lado = 'derecha', className, children, ...props }: CabeceraOrdenableProps) {
  const Flecha = direccion === 'desc' ? IconoBaja : direccion === 'asc' ? IconoSube : IconoOrdenable
  return (
    <Cabecera
      aria-sort={direccion === 'desc' ? 'descending' : direccion === 'asc' ? 'ascending' : 'none'}
      lado={lado}
      className={cn('py-1', className)}
      {...props}
    >
      <button
        type="button"
        onClick={onOrdenar}
        // `uppercase` again: Tailwind's reset sets text-transform: none on buttons, so it is not inherited.
        className={cn(
          'relative inline-flex min-h-8 items-center gap-1 rounded-sm uppercase',
          // The arrow is always after the label. In a right-aligned column it is taken out of the
          // flow and hangs into the gap between columns, so the label ends exactly where the values end.
          lado === 'derecha' ? '-ml-1.5 pl-1.5' : '-mx-1.5 px-1.5',
          'transition-colors duration-150 hover:bg-wash hover:text-ink',
          direccion && 'text-ink',
        )}
      >
        {children}
        <Flecha
          className={cn(
            'size-3.5',
            lado === 'derecha' && 'absolute top-1/2 left-full ml-1 -translate-y-1/2',
            !direccion && 'opacity-60',
          )}
        />
      </button>
    </Cabecera>
  )
}

type CeldaProps = ComponentProps<'td'> & {
  /** Column name, shown as the label when the row is stacked on phones. */
  etiqueta?: string
  /** Same as its header's: identity on the left, the rest on the right. */
  lado?: Lado
}

export function Celda({ etiqueta, lado = 'derecha', className, children, ...props }: CeldaProps) {
  return (
    <td
      role="cell"
      data-label={etiqueta}
      className={cn(
        'px-3 py-3 align-middle',
        claseLado(lado),
        // cn() does not merge classes: only default to nowrap when the caller did not choose.
        lado === 'derecha' && !className?.includes('whitespace-') && 'sm:whitespace-nowrap',
        'max-sm:flex max-sm:items-baseline max-sm:justify-between max-sm:gap-4 max-sm:px-0 max-sm:py-1',
        'max-sm:before:shrink-0 max-sm:before:text-xs max-sm:before:font-semibold max-sm:before:tracking-wider max-sm:before:text-soft max-sm:before:uppercase max-sm:before:content-[attr(data-label)]',
        className,
      )}
      {...props}
    >
      <div className="min-w-0 max-sm:text-right">{children}</div>
    </td>
  )
}
