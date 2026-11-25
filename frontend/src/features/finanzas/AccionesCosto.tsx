import { estadoModal } from '../../shared/lib/useCerrarModal'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { Insignia } from '../../shared/ui/Insignia'
import { Tooltip } from '../../shared/ui/Tooltip'
import { IconoAnular, IconoEditar, IconoMoneda, IconoOjo, IconoReactivar } from '../../shared/ui/icons'
import type { CostoFijoFila } from './finanzasApi'

export type Acciones = {
  search: string
  ocupado: number | undefined
  onActivo: (costo: CostoFijoFila, activar: boolean) => void
}

/** The concept, plus the "Inactivo" pill when it no longer counts. */
export function ConceptoCosto({ costo }: { costo: CostoFijoFila }) {
  return (
    <span className="inline-flex flex-wrap items-center gap-x-2 gap-y-1">
      {costo.concepto}
      {!costo.activo && <Insignia tono="apagada">Inactivo</Insignia>}
    </span>
  )
}

/** Row actions: history, edit, change amount (active only), deactivate / reactivate. */
export function AccionesCosto({ costo, acciones }: { costo: CostoFijoFila; acciones: Acciones }) {
  const ocupado = acciones.ocupado === costo.id
  const ruta = (sufijo: string) => ({ pathname: `/configuracion/costos-fijos/${costo.id}${sufijo}`, search: acciones.search })
  return (
    <div className="flex gap-1 sm:justify-end sm:gap-0.5">
      <Tooltip texto="Ver historial">
        <ButtonLink to={ruta('')} state={estadoModal} variant="ghost" icono aria-label={`Ver historial de ${costo.concepto}`}>
          <IconoOjo className="size-4.5" />
        </ButtonLink>
      </Tooltip>
      <Tooltip texto="Editar">
        <ButtonLink to={ruta('/editar')} state={estadoModal} variant="ghost" icono aria-label={`Editar ${costo.concepto}`}>
          <IconoEditar className="size-4.5" />
        </ButtonLink>
      </Tooltip>
      {costo.activo ? (
        <>
          <Tooltip texto="Cambiar monto">
            <ButtonLink
              to={ruta('/monto')}
              state={estadoModal}
              variant="ghost"
              icono
              aria-label={`Cambiar el monto de ${costo.concepto}`}
            >
              <IconoMoneda className="size-4.5" />
            </ButtonLink>
          </Tooltip>
          <Tooltip texto={ocupado ? 'Desactivando…' : 'Desactivar'}>
            <Button
              variant="ghost"
              icono
              disabled={ocupado}
              aria-label={`Desactivar ${costo.concepto}`}
              onClick={() => acciones.onActivo(costo, false)}
            >
              <span className="inline-flex text-danger">
                <IconoAnular className="size-4.5" />
              </span>
            </Button>
          </Tooltip>
        </>
      ) : (
        <Tooltip texto={ocupado ? 'Reactivando…' : 'Reactivar'}>
          <Button
            variant="ghost"
            icono
            disabled={ocupado}
            aria-label={`Reactivar ${costo.concepto}`}
            onClick={() => acciones.onActivo(costo, true)}
          >
            <IconoReactivar className="size-4.5" />
          </Button>
        </Tooltip>
      )}
    </div>
  )
}
