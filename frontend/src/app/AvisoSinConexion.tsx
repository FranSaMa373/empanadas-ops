import { useMovimientosPendientes } from '../features/pedidos/comandas/movimientosPendientes'
import { Insignia } from '../shared/ui/Insignia'
import { useEnLinea, useUltimaActualizacion } from './useConexion'

const hora = new Intl.DateTimeFormat('es-AR', { hour: '2-digit', minute: '2-digit', hourCycle: 'h23' })

/**
 * S4: while offline, one quiet `aviso` pill in the top bar, "Sin conexión, datos de 20:41" (when
 * the newest data arrived). Everything on screen is that saved copy; actions are refused until
 * the connection comes back, then the pill goes away and the queries refetch on their own.
 * S5: board moves made meanwhile are queued; a small count next to it says how many are still to
 * send (it stays while they go out, or while sending them waits for a working connection).
 */
export function AvisoSinConexion() {
  const enLinea = useEnLinea()
  const ultima = useUltimaActualizacion()
  const pendientes = useMovimientosPendientes().length
  if (enLinea && pendientes === 0) return null
  const texto = ultima > 0 ? `Sin conexión, datos de ${hora.format(ultima)}` : 'Sin conexión'
  const porEnviar = pendientes === 1 ? '1 cambio por enviar' : `${pendientes} cambios por enviar`
  return (
    <span className="inline-flex shrink-0 items-center gap-1.5">
      {!enLinea && (
        <span
          role="status"
          data-sin-conexion
          className="inline-flex shrink-0"
          title="Se ve lo último que se cargó. Los cambios de estado del tablero se envían cuando vuelva la conexión; lo demás, esperá a que vuelva."
        >
          <Insignia tono="aviso">{texto}</Insignia>
        </span>
      )}
      {pendientes > 0 && (
        <span
          role="status"
          data-por-enviar={pendientes}
          className="text-xs font-semibold whitespace-nowrap text-soft"
          title="Cambios de estado hechos sin conexión, en orden; se envían solos cuando vuelve."
        >
          {porEnviar}
        </span>
      )}
    </span>
  )
}
