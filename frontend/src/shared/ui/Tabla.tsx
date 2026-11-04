import type { ComponentProps } from 'react'
import { cn } from '../lib/cn'

/*
 * Table primitives. From 640px up they are a real table. Lists with their own
 * phone layout (Compras, Insumos) hide the table below 640px with `soloEscritorio`
 * and render a <ListaMovil> instead; otherwise (the items of a purchase detail)
 * each row becomes a stacked block, label on the left, value on the right, so
 * nothing scrolls sideways. Explicit roles keep the table semantics when CSS
 * changes the display of the elements.
 *
 * Adding a column (e.g. "Stock" in supplies) is one <Cabecera> plus one <Celda>.
 */

type TablaProps = ComponentProps<'table'> & {
  /** Hidden below 640px: the screen renders its own phone list. */
  soloEscritorio?: boolean
}

export function Tabla({ className, soloEscritorio = false, ...props }: TablaProps) {
  return (
    <div className={cn('overflow-hidden rounded-panel border border-line bg-panel', soloEscritorio && 'max-sm:hidden')}>
      <table role="table" className={cn('w-full border-collapse text-left text-base max-sm:block', className)} {...props} />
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

export function Cabecera({ className, ...props }: ComponentProps<'th'>) {
  return (
    <th
      role="columnheader"
      scope="col"
      className={cn(
        'border-b border-line bg-pastel px-3 py-2 text-xs font-semibold tracking-wider whitespace-nowrap text-soft uppercase',
        className,
      )}
      {...props}
    />
  )
}

type CeldaProps = ComponentProps<'td'> & {
  /** Column name, shown as the label when the row is stacked on phones. */
  etiqueta?: string
}

export function Celda({ etiqueta, className, children, ...props }: CeldaProps) {
  return (
    <td
      role="cell"
      data-label={etiqueta}
      className={cn(
        'px-3 py-3 align-middle',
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
