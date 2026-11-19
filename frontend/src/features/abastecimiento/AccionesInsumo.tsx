import { estadoModal } from '../../shared/lib/useCerrarModal'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { Tooltip } from '../../shared/ui/Tooltip'
import { IconoAnular, IconoEditar, IconoEgresar, IconoOjo, IconoReactivar } from '../../shared/ui/icons'
import type { Insumo } from './abastecimientoApi'

/** What a row needs from the page: the URL search to keep, the pending action and the balances. */
export type Acciones = {
  search: string
  /** The supply being deactivated or reactivated right now. */
  ocupadoId: number | undefined
  onDesactivar: (insumo: Insumo) => void
  onReactivar: (insumo: Insumo) => void
  /** The supply's balance in its base unit; undefined while the balances load (or failed). */
  stockDe: (insumo: Insumo) => number | undefined
}

export type ListaProps = { lista: Insumo[]; nuevos: Set<number>; acciones: Acciones }

/**
 * Row actions as icon buttons, like Productos: eye "Ver detalles" (the unit lives there), pencil
 * "Editar" (name, unit and the stock count), tray "Egresar" ("gasté X"), then ban "Desactivar"
 * (with confirmation) for active supplies or undo "Reactivar" for inactive ones.
 */
export function AccionesInsumo({ insumo, acciones }: { insumo: Insumo; acciones: Acciones }) {
  const ocupado = acciones.ocupadoId === insumo.id
  const sinStock = acciones.stockDe(insumo) === 0
  return (
    <div className="flex gap-2 sm:justify-end sm:gap-1.5">
      <Tooltip texto="Ver detalles">
        <ButtonLink
          to={{ pathname: `/insumos/${insumo.id}`, search: acciones.search }}
          state={estadoModal}
          variant="secondary"
          icono
          aria-label={`Ver detalles de ${insumo.nombre}`}
        >
          <IconoOjo className="size-4.5" />
        </ButtonLink>
      </Tooltip>
      <Tooltip texto="Editar">
        <ButtonLink
          to={{ pathname: `/insumos/${insumo.id}/editar`, search: acciones.search }}
          state={estadoModal}
          variant="secondary"
          icono
          aria-label={`Editar insumo ${insumo.nombre}`}
        >
          <IconoEditar className="size-4.5" />
        </ButtonLink>
      </Tooltip>
      {sinStock ? (
        // aria-disabled, not disabled: it keeps focus so the tooltip can explain why.
        <Tooltip texto="Sin stock para egresar">
          <Button variant="secondary" icono aria-disabled aria-label={`Egresar ${insumo.nombre}: no hay stock`}>
            <IconoEgresar className="size-4.5" />
          </Button>
        </Tooltip>
      ) : (
        <Tooltip texto="Egresar">
          <ButtonLink
            to={{ pathname: `/insumos/${insumo.id}/egresar`, search: acciones.search }}
            state={estadoModal}
            variant="secondary"
            icono
            aria-label={`Egresar stock de ${insumo.nombre}`}
          >
            <IconoEgresar className="size-4.5" />
          </ButtonLink>
        </Tooltip>
      )}
      {insumo.activo ? (
        <Tooltip texto={ocupado ? 'Desactivando…' : 'Desactivar'}>
          <Button
            variant="danger-quiet"
            icono
            aria-label={ocupado ? `Desactivando insumo ${insumo.nombre}` : `Desactivar insumo ${insumo.nombre}`}
            onClick={() => acciones.onDesactivar(insumo)}
            disabled={ocupado}
          >
            <IconoAnular className="size-4.5" />
          </Button>
        </Tooltip>
      ) : (
        <Tooltip texto={ocupado ? 'Reactivando…' : 'Reactivar'}>
          <Button
            variant="secondary"
            icono
            aria-label={ocupado ? `Reactivando insumo ${insumo.nombre}` : `Reactivar insumo ${insumo.nombre}`}
            onClick={() => acciones.onReactivar(insumo)}
            disabled={ocupado}
          >
            <IconoReactivar className="size-4.5" />
          </Button>
        </Tooltip>
      )}
    </div>
  )
}
