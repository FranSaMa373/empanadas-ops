import { estadoModal } from '../../shared/lib/useCerrarModal'
import { IconoAnular, IconoEditar, IconoOjo } from '../../shared/ui/icons'
import { AccionFila, AccionFilaLink } from '../stock/Herramientas'
import type { CompraResumen } from './abastecimientoApi'

/** What the table and the phone list need from the page: the rows, the pending void and the URL search to keep. */
export type ListaProps = {
  lista: CompraResumen[]
  anulandoId: number | undefined
  onAnular: (compra: CompraResumen) => void
  search: string
}

/**
 * The three row actions as quiet icon buttons (Ver detalles, Editar, Anular), each
 * with an accessible name that names the purchase and a visible tooltip.
 * Voided purchases only get "Ver detalles". Anular still asks for confirmation.
 */
export function AccionesCompra({ compra, anulandoId, onAnular, search }: Omit<ListaProps, 'lista'> & { compra: CompraResumen }) {
  const codigo = compra.codigoVisible
  const anulando = anulandoId === compra.id
  return (
    <div className="-ml-2.5 flex gap-0.5 sm:-mr-2 sm:ml-0 sm:justify-end">
      <AccionFilaLink
        to={{ pathname: `/compras/${compra.id}`, search }}
        state={estadoModal}
        pista="Ver detalles"
        nombre={`Ver detalles de la compra ${codigo}`}
        icono={<IconoOjo className="size-4.5" />}
      />
      {!compra.anulada && (
        <>
          <AccionFilaLink
            to={{ pathname: `/compras/${compra.id}/editar`, search }}
            state={estadoModal}
            pista="Editar"
            nombre={`Editar compra ${codigo}`}
            icono={<IconoEditar className="size-4.5" />}
          />
          <AccionFila
            peligro
            pista={anulando ? 'Anulando…' : 'Anular'}
            nombre={anulando ? `Anulando compra ${codigo}` : `Anular compra ${codigo}`}
            icono={<IconoAnular className="size-4.5" />}
            onClick={() => onAnular(compra)}
            disabled={anulando}
          />
        </>
      )}
    </div>
  )
}
