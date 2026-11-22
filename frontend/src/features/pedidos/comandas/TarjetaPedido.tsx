import { useId, useRef } from 'react'
import { cn } from '../../../shared/lib/cn'
import { formatPesos } from '../../../shared/lib/dinero'
import { IconoAlerta } from '../../../shared/ui/icons'
import { Tooltip } from '../../../shared/ui/Tooltip'
import { AccionesPedido } from './AccionesPedido'
import type { PedidoVista } from './comandasApi'
import { textoCombos } from './comandasVista'
import { PastillaPago } from './Pastillas'
import { columnaDe, renglonesCortos, type ColumnaTablero } from './tableroVista'
import { useIniciarArrastre } from './useArrastrePedido'

type Props = {
  pedido: PedidoVista
  /** Prints the order's comanda (again, or for the first time while it waits in Pendiente). */
  onImprimir?: (pedidoId: number) => void
  abierto: boolean
  onAlternar: () => void
  /** This card is the one being dragged: its place in the column stays, faded. */
  arrastrandose?: boolean
  /** The floating copy that follows the pointer: summary only, not interactive. */
  fantasma?: boolean
  /** id of the "tap to open, drag to move" hint. */
  idPista?: string
}

/** Left edge of the card by column, so a glance tells the stage (the column name says it too). */
const BORDE: Record<ColumnaTablero, string> = {
  TOMADO: 'border-l-line-strong',
  EN_PREPARACION: 'border-l-accent',
  PARA_RETIRAR: 'border-l-ok',
  RETIRADO: 'border-l-tan',
  CANCELADO: 'border-l-line',
}

function Chevron({ abierto }: { abierto: boolean }) {
  return (
    <svg
      viewBox="0 0 20 20"
      aria-hidden="true"
      className={cn('size-5 shrink-0 text-soft motion-safe:transition-transform', abierto && 'rotate-180')}
    >
      <path d="M5 8l5 5 5-5" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  )
}

/**
 * One order on the Pedidos board (S13, L18), collapsible. Closed it shows what the counter scans
 * for: the pickup time or MOSTRADOR big, "#41", the name, how many empanadas, the total and the
 * payment pill. Tapping the header opens it (phone, short lines "3× Carne · horno" with the oven
 * count circled as on the paper comanda, stock warnings, and the actions); tapping again closes it.
 * Dragging the header moves the order to the next column (see TableroPedidos).
 */
export function TarjetaPedido({ pedido, onImprimir, abierto, onAlternar, arrastrandose, fantasma, idPista }: Props) {
  const idTitulo = useId()
  const idDetalle = useId()
  const tarjeta = useRef<HTMLElement>(null)
  const iniciarArrastre = useIniciarArrastre()
  const renglones = renglonesCortos(pedido.lineas)
  const combos = textoCombos(pedido.combos)
  const nombre = pedido.nombre?.trim()
  const telefono = pedido.telefono?.trim()
  const cancelado = pedido.estado === 'CANCELADO'
  // Cancelled and delivered orders have no next column, so they do not drag.
  const arrastrable = !cancelado && pedido.estado !== 'RETIRADO'
  const mostrarDetalle = abierto && !fantasma

  return (
    <article
      ref={tarjeta}
      aria-labelledby={idTitulo}
      data-pedido={fantasma ? undefined : pedido.id}
      data-estado={fantasma ? undefined : pedido.estado}
      data-abierto={mostrarDetalle || undefined}
      className={cn(
        'rounded-panel border border-l-4 border-line bg-panel',
        BORDE[columnaDe(pedido.estado)],
        cancelado && 'opacity-80',
        arrastrandose && 'opacity-40',
        fantasma && 'rotate-1 shadow-xl ring-2 ring-accent',
      )}
    >
      <button
        type="button"
        aria-expanded={mostrarDetalle}
        aria-controls={mostrarDetalle ? idDetalle : undefined}
        aria-describedby={idPista}
        tabIndex={fantasma ? -1 : undefined}
        onClick={onAlternar}
        onPointerDown={(e) => {
          if (!fantasma && arrastrable && iniciarArrastre && tarjeta.current) iniciarArrastre(e, pedido, tarjeta.current)
        }}
        onContextMenu={(e) => {
          // A long press on touch starts a drag, not the browser's menu.
          if (e.nativeEvent instanceof PointerEvent && e.nativeEvent.pointerType !== 'mouse') e.preventDefault()
        }}
        className={cn(
          'flex w-full flex-col gap-1 rounded-panel p-2.5 text-left select-none [-webkit-touch-callout:none]',
          'focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-focus',
          arrastrable && 'cursor-grab active:cursor-grabbing',
        )}
      >
        <span id={idTitulo} className="flex w-full items-baseline gap-2 leading-none">
          <span className="min-w-0 flex-1 truncate">
            <span className="sr-only">Retira </span>
            {pedido.mostrador ? (
              <span className="text-base font-bold tracking-wide">MOSTRADOR</span>
            ) : (
              <span className="dinero text-2xl font-bold tracking-tight">{pedido.retiraA}</span>
            )}
          </span>
          <span className="dinero shrink-0 text-sm font-semibold text-soft">
            <span className="sr-only">, pedido </span>#{pedido.numero}
          </span>
          <Chevron abierto={mostrarDetalle} />
        </span>
        {nombre && <span className="block truncate text-sm font-semibold">{nombre}</span>}
        <span className="flex w-full flex-wrap items-center gap-x-2 gap-y-1">
          <span className="dinero font-semibold" title={combos ? `Se aplicó: ${combos}` : undefined}>
            {formatPesos(pedido.total)}
          </span>
          <span className="dinero text-sm text-soft">
            · {pedido.cantidadEmpanadas} {pedido.cantidadEmpanadas === 1 ? 'empanada' : 'empanadas'}
          </span>
          <span className="ml-auto">
            <PastillaPago pago={pedido.pago} medio={pedido.medioPago} />
          </span>
        </span>
      </button>

      {mostrarDetalle && (
        <div id={idDetalle} className="flex flex-col gap-1.5 border-t border-line px-2.5 pt-1.5 pb-2.5">
          {telefono && <p className="dinero truncate text-sm text-soft">{telefono}</p>}

          <ul className="space-y-0.5 text-sm leading-tight" aria-label="Gustos; el número en círculo va al horno">
            {renglones.map((r) => (
              <li key={r.clave} className="flex items-center gap-1" title={r.nombre}>
                {r.horno ? (
                  <span className="dinero inline-flex size-5.5 shrink-0 items-center justify-center rounded-full border-[1.5px] border-ink text-xs font-bold">
                    {r.cantidad}
                  </span>
                ) : (
                  <span className="dinero inline-flex w-5.5 shrink-0 justify-center font-bold">{r.cantidad}</span>
                )}
                <span className="min-w-0 truncate">
                  × {r.gusto} <span className="text-soft">· {r.horno ? 'horno' : 'frita'}</span>
                </span>
              </li>
            ))}
          </ul>

          {combos && <p className="text-xs text-soft">Combos: {combos}</p>}

          {pedido.avisosStock.length > 0 && (
            <Tooltip texto={pedido.avisosStock.join(' ')} alinear="auto">
              <span
                role="img"
                tabIndex={0}
                data-avisos-stock
                aria-label={`Avisos de stock: ${pedido.avisosStock.join(' ')}`}
                className="inline-flex items-center gap-1 rounded-control text-sm font-semibold text-accent"
              >
                <IconoAlerta className="size-4.5" />
                Avisos de stock
              </span>
            </Tooltip>
          )}

          <AccionesPedido pedido={pedido} onImprimir={onImprimir} />
        </div>
      )}
    </article>
  )
}
