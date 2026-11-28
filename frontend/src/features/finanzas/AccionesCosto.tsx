import { estadoModal } from '../../shared/lib/useCerrarModal'
import { AccionFila, AccionFilaLink, AccionesFila } from '../../shared/ui/AccionFila'
import { Insignia } from '../../shared/ui/Insignia'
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

/** Row actions (the shared quiet AccionFila): history, edit, change amount (active only), deactivate / reactivate. */
export function AccionesCosto({ costo, acciones }: { costo: CostoFijoFila; acciones: Acciones }) {
  const ocupado = acciones.ocupado === costo.id
  const ruta = (sufijo: string) => ({ pathname: `/configuracion/costos-fijos/${costo.id}${sufijo}`, search: acciones.search })
  return (
    <AccionesFila>
      <AccionFilaLink
        to={ruta('')}
        state={estadoModal}
        pista="Ver historial"
        nombre={`Ver historial de ${costo.concepto}`}
        icono={<IconoOjo className="size-4.5" />}
      />
      <AccionFilaLink
        to={ruta('/editar')}
        state={estadoModal}
        pista="Editar"
        nombre={`Editar ${costo.concepto}`}
        icono={<IconoEditar className="size-4.5" />}
      />
      {costo.activo ? (
        <>
          <AccionFilaLink
            to={ruta('/monto')}
            state={estadoModal}
            pista="Cambiar monto"
            nombre={`Cambiar el monto de ${costo.concepto}`}
            icono={<IconoMoneda className="size-4.5" />}
          />
          <AccionFila
            peligro
            pista={ocupado ? 'Desactivando…' : 'Desactivar'}
            nombre={ocupado ? `Desactivando ${costo.concepto}` : `Desactivar ${costo.concepto}`}
            icono={<IconoAnular className="size-4.5" />}
            disabled={ocupado}
            onClick={() => acciones.onActivo(costo, false)}
          />
        </>
      ) : (
        <AccionFila
          pista={ocupado ? 'Reactivando…' : 'Reactivar'}
          nombre={ocupado ? `Reactivando ${costo.concepto}` : `Reactivar ${costo.concepto}`}
          icono={<IconoReactivar className="size-4.5" />}
          disabled={ocupado}
          onClick={() => acciones.onActivo(costo, true)}
        />
      )}
    </AccionesFila>
  )
}
