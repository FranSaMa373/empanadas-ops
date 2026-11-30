import { Insignia } from '../shared/ui/Insignia'
import { useEnLinea, useUltimaActualizacion } from './useConexion'

const hora = new Intl.DateTimeFormat('es-AR', { hour: '2-digit', minute: '2-digit', hourCycle: 'h23' })

/**
 * S4: while offline, one quiet `aviso` pill in the top bar, "Sin conexión, datos de 20:41" (when
 * the newest data arrived). Everything on screen is that saved copy; actions are refused until
 * the connection comes back, then the pill goes away and the queries refetch on their own.
 */
export function AvisoSinConexion() {
  const enLinea = useEnLinea()
  const ultima = useUltimaActualizacion()
  if (enLinea) return null
  const texto = ultima > 0 ? `Sin conexión, datos de ${hora.format(ultima)}` : 'Sin conexión'
  return (
    <span
      role="status"
      data-sin-conexion
      className="inline-flex shrink-0"
      title="Se ve lo último que se cargó. Para guardar cambios, esperá a que vuelva la conexión."
    >
      <Insignia tono="aviso">{texto}</Insignia>
    </span>
  )
}
