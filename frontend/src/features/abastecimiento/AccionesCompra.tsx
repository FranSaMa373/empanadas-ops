import { estadoModal } from '../../shared/lib/useCerrarModal'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { Tooltip } from '../../shared/ui/Tooltip'
import { IconoAnular, IconoEditar, IconoOjo } from '../../shared/ui/icons'
import type { CompraResumen } from './abastecimientoApi'

/** What the table and the phone list need from the page: the rows, the pending void and the URL search to keep. */
export type ListaProps = {
  lista: CompraResumen[]
  anulandoId: number | undefined
  onAnular: (compra: CompraResumen) => void
  search: string
}

/**
 * The three row actions as icon buttons (Ver detalles, Editar, Anular), each
 * with an accessible name that names the purchase and a visible tooltip.
 * Voided purchases only get "Ver detalles". Anular still asks for confirmation.
 */
export function AccionesCompra({ compra, anulandoId, onAnular, search }: Omit<ListaProps, 'lista'> & { compra: CompraResumen }) {
  const codigo = compra.codigoVisible
  const anulando = anulandoId === compra.id
  return (
    <div className="flex gap-2 sm:justify-end sm:gap-1.5">
      <Tooltip texto="Ver detalles">
        <ButtonLink
          to={{ pathname: `/compras/${compra.id}`, search }}
          state={estadoModal}
          variant="secondary"
          icono
          aria-label={`Ver detalles de la compra ${codigo}`}
        >
          <IconoOjo className="size-4.5" />
        </ButtonLink>
      </Tooltip>
      {!compra.anulada && (
        <>
          <Tooltip texto="Editar">
            <ButtonLink
              to={{ pathname: `/compras/${compra.id}/editar`, search }}
              state={estadoModal}
              variant="secondary"
              icono
              aria-label={`Editar compra ${codigo}`}
            >
              <IconoEditar className="size-4.5" />
            </ButtonLink>
          </Tooltip>
          <Tooltip texto={anulando ? 'Anulando…' : 'Anular'}>
            <Button
              variant="danger-quiet"
              icono
              aria-label={anulando ? `Anulando compra ${codigo}` : `Anular compra ${codigo}`}
              onClick={() => onAnular(compra)}
              disabled={anulando}
            >
              <IconoAnular className="size-4.5" />
            </Button>
          </Tooltip>
        </>
      )}
    </div>
  )
}
