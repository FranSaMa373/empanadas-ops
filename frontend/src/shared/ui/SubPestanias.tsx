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
 * If the tabs ever overflow (a narrow phone) they scroll sideways with no visible scrollbar.
 */
export function SubPestanias({ etiqueta, pestanias }: Props) {
  const { pathname } = useLocation()

  return (
    <nav
      aria-label={etiqueta}
      className="mb-3 overflow-x-auto overflow-y-hidden [scrollbar-width:none] sm:mb-4 [&::-webkit-scrollbar]:hidden"
    >
      {/* The baseline is an inset shadow under the tabs, so nothing pokes out and makes the nav scroll. */}
      <ul className="flex w-max min-w-full gap-1 shadow-[inset_0_-1px_0_var(--color-line)]">
        {pestanias.map((pestania) => {
          const actual = pestania.activa ? pestania.activa(pathname) : pathname === pestania.to
          return (
            <li key={pestania.to}>
              <Link
                to={pestania.to}
                aria-current={actual ? 'page' : undefined}
                className={cn(
                  'inline-flex min-h-9 items-center border-b-2 px-2.5 text-base pointer-coarse:min-h-11 pointer-coarse:px-3 font-semibold whitespace-nowrap transition-colors duration-150 focus-visible:-outline-offset-2',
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
