import { estadoModal } from '../../shared/lib/useCerrarModal'
import { IconoAnular, IconoEditar, IconoEgresar, IconoOjo, IconoReactivar } from '../../shared/ui/icons'
import { AccionFila, AccionFilaLink } from '../stock/Herramientas'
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
 * Row actions as quiet icon buttons with tooltips, like Productos: eye "Ver detalles" (the unit lives there), pencil
 * "Editar" (name, unit and the stock count), tray "Egresar" ("gasté X"), then ban "Desactivar"
 * (with confirmation) for active supplies or undo "Reactivar" for inactive ones.
 */
export function AccionesInsumo({ insumo, acciones }: { insumo: Insumo; acciones: Acciones }) {
  const ocupado = acciones.ocupadoId === insumo.id
  const sinStock = acciones.stockDe(insumo) === 0
  return (
    <div className="-ml-2.5 flex gap-0.5 sm:-mr-2 sm:ml-0 sm:justify-end">
      <AccionFilaLink
        to={{ pathname: `/insumos/${insumo.id}`, search: acciones.search }}
        state={estadoModal}
        pista="Ver detalles"
        nombre={`Ver detalles de ${insumo.nombre}`}
        icono={<IconoOjo className="size-4.5" />}
      />
      <AccionFilaLink
        to={{ pathname: `/insumos/${insumo.id}/editar`, search: acciones.search }}
        state={estadoModal}
        pista="Editar"
        nombre={`Editar insumo ${insumo.nombre}`}
        icono={<IconoEditar className="size-4.5" />}
      />
      {sinStock ? (
        // aria-disabled, not disabled: it keeps focus so the tooltip can explain why.
        <AccionFila
          aria-disabled
          pista="Sin stock para egresar"
          nombre={`Egresar ${insumo.nombre}: no hay stock`}
          icono={<IconoEgresar className="size-4.5" />}
        />
      ) : (
        <AccionFilaLink
          to={{ pathname: `/insumos/${insumo.id}/egresar`, search: acciones.search }}
          state={estadoModal}
          pista="Egresar"
          nombre={`Egresar stock de ${insumo.nombre}`}
          icono={<IconoEgresar className="size-4.5" />}
        />
      )}
      {insumo.activo ? (
        <AccionFila
          peligro
          pista={ocupado ? 'Desactivando…' : 'Desactivar'}
          nombre={ocupado ? `Desactivando insumo ${insumo.nombre}` : `Desactivar insumo ${insumo.nombre}`}
          icono={<IconoAnular className="size-4.5" />}
          onClick={() => acciones.onDesactivar(insumo)}
          disabled={ocupado}
        />
      ) : (
        <AccionFila
          pista={ocupado ? 'Reactivando…' : 'Reactivar'}
          nombre={ocupado ? `Reactivando insumo ${insumo.nombre}` : `Reactivar insumo ${insumo.nombre}`}
          icono={<IconoReactivar className="size-4.5" />}
          onClick={() => acciones.onReactivar(insumo)}
          disabled={ocupado}
        />
      )}
    </div>
  )
}
