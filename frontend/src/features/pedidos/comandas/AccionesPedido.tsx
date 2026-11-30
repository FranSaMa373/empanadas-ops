import { useQueryClient } from '@tanstack/react-query'
import { useState, type ReactNode } from 'react'
import { enLinea } from '../../../api/conexion'
import { cn } from '../../../shared/lib/cn'
import { mensajeDeError } from '../../../shared/lib/errores'
import { Alert } from '../../../shared/ui/Alert'
import { Button } from '../../../shared/ui/Button'
import { AccionesDialog, CuerpoDialog, Dialog, PieDialog } from '../../../shared/ui/Dialog'
import { IconoCancelar, IconoCobrar, IconoIzquierda, IconoReactivar, IconoReimprimir } from '../../../shared/ui/icons'
import { Tooltip } from '../../../shared/ui/Tooltip'
import type { PedidoVista } from './comandasApi'
import { tituloPedido } from './comandasVista'
import { encolarMovimiento, hayQueEncolar, MENSAJE_PRIMERA_IMPRESION } from './movimientosPendientes'
import { useAccionPedido, type AccionPedido } from './queries'
import { COLUMNAS, columnaDe, estadoAnterior } from './tableroVista'

type Props = {
  pedido: PedidoVista
  onImprimir?: (pedidoId: number) => void
}

// Compact, but every target stays 44px at any width.
const BOTON = 'min-h-11 px-3 text-base'

/** Cancelar is a quiet borderless danger icon (artboard 03): red ink, a danger wash on hover. */
const PELIGRO = cn(
  'inline-flex size-11 shrink-0 items-center justify-center rounded-control text-danger transition-colors duration-150',
  'hover:bg-danger-wash active:bg-danger-wash disabled:cursor-not-allowed disabled:opacity-50',
)

/** An icon-only secondary action: its name is the aria-label and the tooltip, never a visible word. */
function AccionIcono(props: {
  nombre: string
  pista: string
  peligro?: boolean
  disabled: boolean
  onClick: () => void
  children: ReactNode
}) {
  return (
    <Tooltip texto={props.pista} alinear="fin">
      {props.peligro ? (
        <button
          type="button"
          className={PELIGRO}
          aria-label={props.nombre}
          disabled={props.disabled}
          onClick={props.onClick}
        >
          {props.children}
        </button>
      ) : (
        <Button variant="secondary" icono aria-label={props.nombre} disabled={props.disabled} onClick={props.onClick}>
          {props.children}
        </Button>
      )}
    </Tooltip>
  )
}

/**
 * The actions an order allows in its state (mirrors Pedido.java; the backend still answers 409 with
 * its message if the order moved meanwhile, and that message is shown here). ONE primary button
 * moves the card to the next column (L18): "Imprimir" while it waits in Pendiente (or "A preparación"
 * when it was already printed and went back: no second print), "Está listo" in preparation,
 * "Entregado" only from Para retirar / En camino (S13 c, L16, L17). Dragging the card to the next
 * column does the same. "Volver a …" (one column back, S2), Cobrar (or Anular cobro), Reimprimir and
 * Cancelar are icon buttons. Offline, the state moves are queued and sent when the connection
 * returns (S5); the first "Imprimir" is not (it says why), and the rest stays refused (S4).
 */
export function AccionesPedido({ pedido, onImprimir }: Props) {
  const accion = useAccionPedido(pedido.id)
  const queryClient = useQueryClient()
  const [aviso, setAviso] = useState<string | null>(null)
  const [eligiendoMedio, setEligiendoMedio] = useState(false)
  const [confirmandoCancelar, setConfirmandoCancelar] = useState(false)

  const { estado, pago } = pedido
  const titulo = tituloPedido(pedido)
  const ocupado = accion.isPending

  function hacer(a: AccionPedido, despues?: () => void) {
    setAviso(null)
    const esMovimiento = a.tipo === 'listo' || a.tipo === 'retirado' || a.tipo === 'volver' || a.tipo === 'preparar'
    if (esMovimiento && hayQueEncolar()) {
      accion.reset()
      encolarMovimiento(pedido, [a.tipo], queryClient)
      return despues?.()
    }
    accion.mutate(a, { onSuccess: () => despues?.() })
  }

  function imprimir(imprimirAhora: (pedidoId: number) => void) {
    accion.reset()
    if (enLinea()) {
      setAviso(null)
      imprimirAhora(pedido.id)
    } else setAviso(MENSAJE_PRIMERA_IMPRESION)
  }

  if (estado === 'CANCELADO') return null

  const principal: { texto: string; hacer: () => void } | null =
    estado === 'TOMADO'
      ? pedido.impresoEn
        ? { texto: 'A preparación', hacer: () => hacer({ tipo: 'preparar' }) }
        : onImprimir
          ? { texto: 'Imprimir', hacer: () => imprimir(onImprimir) }
          : null
      : estado === 'EN_PREPARACION' || estado === 'EN_CAMINO'
        ? { texto: 'Está listo', hacer: () => hacer({ tipo: 'listo' }) }
        : estado === 'PARA_RETIRAR'
          ? { texto: 'Entregado', hacer: () => hacer({ tipo: 'retirado' }) }
          : null
  const puedeCancelar = estado !== 'RETIRADO' && pago === 'SIN_PAGAR'
  const anterior = estadoAnterior(estado)
  const tituloAnterior = anterior && COLUMNAS.find((c) => c.id === columnaDe(anterior))?.titulo

  return (
    <div className="space-y-1.5">
      {eligiendoMedio ? (
        <div role="group" aria-label={`¿Cómo pagó el pedido ${titulo}?`} className="flex flex-wrap gap-1">
          <Button
            variant="secondary"
            className={BOTON}
            disabled={ocupado}
            onClick={() => hacer({ tipo: 'cobrar', medio: 'MERCADO_PAGO' }, () => setEligiendoMedio(false))}
          >
            Mercado Pago
          </Button>
          <Button
            variant="secondary"
            className={BOTON}
            disabled={ocupado}
            onClick={() => hacer({ tipo: 'cobrar', medio: 'EFECTIVO' }, () => setEligiendoMedio(false))}
          >
            Efectivo
          </Button>
          <Button variant="ghost" className={BOTON} disabled={ocupado} onClick={() => setEligiendoMedio(false)}>
            Volver
          </Button>
        </div>
      ) : (
        // Wraps: a narrow column puts the icons under the primary action, right-aligned.
        <div className="flex flex-wrap items-center gap-1">
          {principal && (
            <Button
              className={`${BOTON} flex-[1_0_auto] whitespace-nowrap`}
              data-accion-principal
              disabled={ocupado}
              onClick={principal.hacer}
            >
              {principal.texto}
            </Button>
          )}
          <div className="ml-auto flex shrink-0 gap-1">
            {tituloAnterior && (
              <AccionIcono
                nombre={`Volver el pedido ${titulo} a ${tituloAnterior}`}
                pista={`Volver a ${tituloAnterior}`}
                disabled={ocupado}
                onClick={() => hacer({ tipo: 'volver' })}
              >
                <IconoIzquierda className="size-4.5" />
              </AccionIcono>
            )}
            {pago === 'SIN_PAGAR' ? (
              <AccionIcono
                nombre={`Cobrar el pedido ${titulo}`}
                pista="Cobrar"
                disabled={ocupado}
                onClick={() => {
                  accion.reset()
                  setEligiendoMedio(true)
                }}
              >
                <IconoCobrar className="size-4.5" />
              </AccionIcono>
            ) : (
              <AccionIcono
                nombre={`Anular el cobro del pedido ${titulo}`}
                pista="Anular cobro"
                disabled={ocupado}
                onClick={() => hacer({ tipo: 'anular-cobro' })}
              >
                <IconoReactivar className="size-4.5" />
              </AccionIcono>
            )}
            {onImprimir && (estado !== 'TOMADO' || pedido.impresoEn) && (
              <AccionIcono
                nombre={`Reimprimir la comanda del pedido ${titulo}`}
                pista="Reimprimir"
                disabled={ocupado}
                onClick={() => onImprimir(pedido.id)}
              >
                <IconoReimprimir className="size-4.5" />
              </AccionIcono>
            )}
            {puedeCancelar && (
              <AccionIcono
                nombre={`Cancelar el pedido ${titulo}`}
                pista="Cancelar"
                peligro
                disabled={ocupado}
                onClick={() => {
                  accion.reset()
                  setConfirmandoCancelar(true)
                }}
              >
                <IconoCancelar className="size-4.5" />
              </AccionIcono>
            )}
          </div>
        </div>
      )}

      {ocupado && (
        <p role="status" className="text-xs text-soft">
          Guardando…
        </p>
      )}
      {aviso && <Alert className="text-sm">{aviso}</Alert>}
      {accion.isError && !confirmandoCancelar && <Alert className="text-sm">{mensajeDeError(accion.error)}</Alert>}

      {confirmandoCancelar && (
        <Dialog
          titulo={`¿Cancelar el pedido ${titulo}?`}
          onCerrar={() => setConfirmandoCancelar(false)}
        >
          <CuerpoDialog className="space-y-4">
            <p className="text-sm">Sus {pedido.cantidadEmpanadas} empanadas vuelven al stock. No se cobra.</p>
            {accion.isError && <Alert>{mensajeDeError(accion.error)}</Alert>}
          </CuerpoDialog>
          <PieDialog>
            <span />
            <AccionesDialog>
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
            </AccionesDialog>
          </PieDialog>
        </Dialog>
      )}
    </div>
  )
}
