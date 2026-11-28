import { Link, useLocation } from 'react-router'
import { cn } from '../lib/cn'

export type Pestania = {
  to: string
  etiqueta: string
  /**
   * Whether this tab is the current one for a path. Defaults to an exact match; a list tab
   * whose dialogs live under it ("/insumos/nuevo") says so here.
   */
  activa?: (pathname: string) => boolean
}

type Props = {
  /** Accessible name of the nav, e.g. "Secciones de Insumos". */
  etiqueta: string
  pestanias: readonly Pestania[]
}

/**
 * Sub-tabs of one sidebar section ("Insumos | Movimientos"). Each tab is a route, so they are
 * links in a <nav>, not an ARIA tablist: the current one carries aria-current="page" and a
 * Bordo underline. The list's filters are not carried over; each tab keeps its own URL query.
 */
export function SubPestanias({ etiqueta, pestanias }: Props) {
  const { pathname } = useLocation()

  return (
    <nav aria-label={etiqueta} className="mb-4 overflow-x-auto border-b border-line sm:mb-5">
      <ul className="-mb-px flex gap-1">
        {pestanias.map((pestania) => {
          const actual = pestania.activa ? pestania.activa(pathname) : pathname === pestania.to
          return (
            <li key={pestania.to}>
              <Link
                to={pestania.to}
                aria-current={actual ? 'page' : undefined}
                className={cn(
                  'inline-flex min-h-11 items-center border-b-2 px-3 text-base font-semibold whitespace-nowrap transition-colors duration-150 focus-visible:-outline-offset-2',
                  actual
                    ? 'border-bordo text-ink'
                    : 'border-transparent text-soft hover:border-line-strong hover:text-ink',
                )}
              >
                {pestania.etiqueta}
              </Link>
            </li>
          )
        })}
      </ul>
    </nav>
  )
}
