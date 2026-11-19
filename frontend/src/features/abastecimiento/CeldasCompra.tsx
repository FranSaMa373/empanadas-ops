import { Insignia } from '../../shared/ui/Insignia'

/** Pieces shared by the desktop table (TablaCompras) and the phone list (ListaComprasMovil). */

export function EstadoCompra({ anulada }: { anulada: boolean }) {
  return anulada ? <Insignia tono="apagada">Anulada</Insignia> : <Insignia tono="ok">Vigente</Insignia>
}
