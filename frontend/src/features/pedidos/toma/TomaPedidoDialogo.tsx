import { useCerrarModal } from '../../../shared/lib/useCerrarModal'
import { Dialog } from '../../../shared/ui/Dialog'
import { TomaPedido } from './TomaPedidoPage'

/**
 * Route /pedidos/nuevo (S10): the order screen in a large dialog over the Pedidos list, which keeps
 * running the print queue underneath. Near the full viewport and without a header, so artboard 05
 * keeps its whole width and height; its only close control is the X at the right end of the comanda's
 * head (S11: icon only, aria-label "Cerrar").
 */
export function TomaPedidoDialogo() {
  const cerrar = useCerrarModal('/pedidos')
  return (
    <Dialog titulo="Tomar pedido" ancho="xl" cabecera={false} onCerrar={cerrar}>
      <TomaPedido />
    </Dialog>
  )
}
