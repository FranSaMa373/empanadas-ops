import { Button } from './Button'
import { IconoFlecha } from './icons'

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

/** "Mostrando 21–40 de 47 compras · Anterior · Página 2 de 3 · Siguiente". Hidden when it all fits in one page. */
export function Paginador({ pagina, totalPaginas, tamanio, total, unidad, etiqueta, onCambiar }: Props) {
  if (totalPaginas <= 1) return null

  const desde = pagina * tamanio + 1
  const hasta = Math.min(total, (pagina + 1) * tamanio)
  const primera = pagina <= 0
  const ultima = pagina >= totalPaginas - 1

  return (
    <nav
      aria-label={etiqueta}
      className="mt-3 flex flex-col gap-2 text-sm text-soft sm:flex-row sm:items-center sm:justify-between"
    >
      <p aria-live="polite">
        Mostrando{' '}
        <span className="dinero font-semibold text-ink">
          {numero.format(desde)}–{numero.format(hasta)}
        </span>{' '}
        de <span className="dinero">{numero.format(total)}</span> {total === 1 ? unidad[0] : unidad[1]}
      </p>
      <div className="flex items-center justify-between gap-3 sm:justify-end">
        {/* aria-disabled, not disabled: the button keeps keyboard focus when it reaches an end. */}
        <Button variant="secondary" aria-disabled={primera} onClick={() => !primera && onCambiar(pagina - 1)}>
          <IconoFlecha className="size-4 rotate-180" />
          Anterior
        </Button>
        <span className="dinero whitespace-nowrap">
          Página {numero.format(pagina + 1)} de {numero.format(totalPaginas)}
        </span>
        <Button variant="secondary" aria-disabled={ultima} onClick={() => !ultima && onCambiar(pagina + 1)}>
          Siguiente
          <IconoFlecha className="size-4" />
        </Button>
      </div>
    </nav>
  )
}
