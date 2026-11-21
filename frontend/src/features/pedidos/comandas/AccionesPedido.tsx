import { useState } from 'react'
import { mensajeDeError } from '../../../shared/lib/errores'
import { Alert } from '../../../shared/ui/Alert'
import { Button } from '../../../shared/ui/Button'
import { CuerpoDialog, Dialog, PieDialog } from '../../../shared/ui/Dialog'
import type { PedidoVista } from './comandasApi'
import { tituloPedido } from './comandasVista'
import { useAccionPedido, type AccionPedido } from './queries'

type Props = {
  pedido: PedidoVista
  onReimprimir?: (pedidoId: number) => void
}

// Big touch targets for the counter: taller than the default buttons, text-lg.
const GRANDE = 'min-h-12 px-4 text-lg sm:min-h-12'

/**
 * The actions an order allows in its state (mirrors the rules in Pedido.java; the backend still
 * answers 409 with its message if the order moved meanwhile, and that message is shown here).
 */
export function AccionesPedido({ pedido, onReimprimir }: Props) {
  const accion = useAccionPedido(pedido.id)
  const [eligiendoMedio, setEligiendoMedio] = useState(false)
  const [confirmandoCancelar, setConfirmandoCancelar] = useState(false)

  const { estado, pago } = pedido
  const cancelado = estado === 'CANCELADO'
  const preparando = estado === 'EN_PREPARACION' || estado === 'EN_CAMINO'
  const puedeListo = preparando
  const puedeRetirado = preparando || estado === 'PARA_RETIRAR'
  const puedeCobrar = !cancelado && pago === 'SIN_PAGAR'
  const puedeAnularCobro = !cancelado && pago === 'PAGADO'
  const puedeCancelar = !cancelado && estado !== 'RETIRADO' && pago === 'SIN_PAGAR'
  const titulo = tituloPedido(pedido)
  const ocupado = accion.isPending

  function hacer(a: AccionPedido, despues?: () => void) {
    accion.mutate(a, { onSuccess: () => despues?.() })
  }

  if (cancelado) return null

  return (
    <div className="space-y-2 border-t border-line pt-3">
      {estado === 'TOMADO' && <p className="text-sm text-soft">Esperando que salga la comanda impresa.</p>}

      {eligiendoMedio ? (
        <div role="group" aria-label={`¿Cómo pagó el pedido ${titulo}?`} className="space-y-2">
          <p className="font-semibold">¿Cómo pagó?</p>
          <div className="flex flex-wrap gap-2">
            <Button
              className={GRANDE}
              disabled={ocupado}
              onClick={() => hacer({ tipo: 'cobrar', medio: 'MERCADO_PAGO' }, () => setEligiendoMedio(false))}
            >
              Mercado Pago
            </Button>
            <Button
              className={GRANDE}
              disabled={ocupado}
              onClick={() => hacer({ tipo: 'cobrar', medio: 'EFECTIVO' }, () => setEligiendoMedio(false))}
            >
              Efectivo
            </Button>
            <Button variant="ghost" className={GRANDE} disabled={ocupado} onClick={() => setEligiendoMedio(false)}>
              Volver
            </Button>
          </div>
        </div>
      ) : (
        <div className="flex flex-wrap gap-2">
          {puedeListo && (
            <Button className={GRANDE} disabled={ocupado} onClick={() => hacer({ tipo: 'listo' })}>
              Listo
            </Button>
          )}
          {puedeRetirado && (
            <Button
              variant={puedeListo ? 'secondary' : 'primary'}
              className={GRANDE}
              disabled={ocupado}
              onClick={() => hacer({ tipo: 'retirado' })}
            >
              Retirado
            </Button>
          )}
          {puedeCobrar && (
            <Button
              variant="secondary"
              className={GRANDE}
              disabled={ocupado}
              onClick={() => {
                accion.reset()
                setEligiendoMedio(true)
              }}
            >
              Cobrar
            </Button>
          )}
          {onReimprimir && (
            <Button variant="secondary" className={GRANDE} disabled={ocupado} onClick={() => onReimprimir(pedido.id)}>
              Reimprimir
            </Button>
          )}
          {puedeAnularCobro && (
            <Button variant="ghost" className={GRANDE} disabled={ocupado} onClick={() => hacer({ tipo: 'anular-cobro' })}>
              Anular cobro
            </Button>
          )}
          {puedeCancelar && (
            <Button
              variant="danger-quiet"
              className={GRANDE}
              disabled={ocupado}
              onClick={() => {
                accion.reset()
                setConfirmandoCancelar(true)
              }}
            >
              Cancelar
            </Button>
          )}
        </div>
      )}

      {ocupado && (
        <p role="status" className="text-sm text-soft">
          Guardando…
        </p>
      )}
      {accion.isError && !confirmandoCancelar && <Alert>{mensajeDeError(accion.error)}</Alert>}

      {confirmandoCancelar && (
        <Dialog
          titulo={`¿Cancelar el pedido ${titulo}?`}
          descripcion="Es para pedidos tomados por error o que no se van a retirar."
          onCerrar={() => setConfirmandoCancelar(false)}
        >
          <CuerpoDialog className="space-y-2">
            {pedido.impresoEn ? (
              <p>
                Sus {pedido.cantidadEmpanadas} empanadas vuelven al stock. Lo que se produjo de más para este pedido no se
                descuenta.
              </p>
            ) : (
              <p>Todavía no se imprimió, así que no se había descontado stock.</p>
            )}
            <p className="text-soft">El pedido queda en la lista como cancelado y no se cobra.</p>
            {accion.isError && <Alert>{mensajeDeError(accion.error)}</Alert>}
          </CuerpoDialog>
          <PieDialog>
            <Button variant="secondary" data-autofocus disabled={ocupado} onClick={() => setConfirmandoCancelar(false)}>
              Volver
            </Button>
            <Button
              variant="danger"
              disabled={ocupado}
              onClick={() => hacer({ tipo: 'cancelar' }, () => setConfirmandoCancelar(false))}
            >
              {ocupado ? 'Cancelando…' : 'Cancelar pedido'}
            </Button>
          </PieDialog>
        </Dialog>
      )}
    </div>
  )
}
