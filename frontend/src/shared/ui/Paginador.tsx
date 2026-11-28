import { Button } from './Button'
import { IconoFlecha, IconoIzquierda } from './icons'
import { Tooltip } from './Tooltip'

type Props = {
  /** Current page, starting at 0 (as the API counts). */
  pagina: number
  totalPaginas: number
  tamanio: number
  total: number
  /** Singular and plural: ['compra', 'compras']. */
  unidad: [string, string]
  /** Accessible name of the nav, e.g. "Paginación de compras". */
  etiqueta: string
  onCambiar: (pagina: number) => void
}

const numero = new Intl.NumberFormat('es-AR')

/**
 * "Mostrando 21–40 de 47 compras · Página 2 de 3 · ‹ ›": the arrows are icon-only buttons named
 * "Página anterior" / "Página siguiente" (aria-label and tooltip). Hidden when it all fits in one page.
 */
export function Paginador({ pagina, totalPaginas, tamanio, total, unidad, etiqueta, onCambiar }: Props) {
  if (totalPaginas <= 1) return null

  const desde = pagina * tamanio + 1
  const hasta = Math.min(total, (pagina + 1) * tamanio)
  const primera = pagina <= 0
  const ultima = pagina >= totalPaginas - 1

  return (
    <nav
      aria-label={etiqueta}
      className="mt-3 flex flex-wrap items-center justify-between gap-x-4 gap-y-1 text-sm text-soft"
    >
      <p aria-live="polite">
        Mostrando{' '}
        <span className="dinero font-semibold text-ink">
          {numero.format(desde)}–{numero.format(hasta)}
        </span>{' '}
        de <span className="dinero">{numero.format(total)}</span> {total === 1 ? unidad[0] : unidad[1]}
      </p>
      <div className="flex items-center gap-1">
        <span className="dinero mr-2 whitespace-nowrap">
          Página {numero.format(pagina + 1)} de {numero.format(totalPaginas)}
        </span>
        {/* aria-disabled, not disabled: the button keeps keyboard focus when it reaches an end. */}
        <Tooltip texto="Página anterior" alinear="fin">
          <Button
            variant="secondary"
            icono
            aria-label="Página anterior"
            aria-disabled={primera}
            onClick={() => !primera && onCambiar(pagina - 1)}
          >
            <IconoIzquierda className="size-4.5" />
          </Button>
        </Tooltip>
        <Tooltip texto="Página siguiente" alinear="fin">
          <Button
            variant="secondary"
            icono
            aria-label="Página siguiente"
            aria-disabled={ultima}
            onClick={() => !ultima && onCambiar(pagina + 1)}
          >
            <IconoFlecha className="size-4.5" />
          </Button>
        </Tooltip>
      </div>
    </nav>
  )
}
