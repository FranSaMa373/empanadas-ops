import { useId, useRef } from 'react'
import { cn } from '../../../shared/lib/cn'
import { formatPesos } from '../../../shared/lib/dinero'
import { IconoAbajo, IconoAlerta, IconoBolsa, IconoMostrador, IconoMoto, IconoProductos, IconoTelefono } from '../../../shared/ui/icons'
import { AccionesPedido } from './AccionesPedido'
import type { PedidoVista } from './comandasApi'
import { textoCombos } from './comandasVista'
import { PastillaPago } from './Pastillas'
import { renglonesCortos } from './tableroVista'
import { useIniciarArrastre } from './useArrastrePedido'

type Props = {
  pedido: PedidoVista
  /** Prints the order's comanda (again, or for the first time while it waits in Pendiente). */
  onImprimir?: (pedidoId: number) => void
  abierto: boolean
  onAlternar: () => void
  /** This card is the one being dragged: its place in the column stays as a dashed gap. */
  arrastrandose?: boolean
  /** The floating copy that follows the pointer: summary only, not interactive. */
  fantasma?: boolean
  /** id of the "tap to open, drag to move" hint. */
  idPista?: string
}

/** How it leaves the shop, as a small icon next to the time: bag (pick-up), motorbike (on its way), counter. */
function Modo({ pedido }: { pedido: PedidoVista }) {
  if (pedido.mostrador) return <IconoMostrador className="size-4 text-soft" />
  if (pedido.estado === 'EN_CAMINO') {
    return (
      <span className="inline-flex items-center gap-1 text-xs font-medium whitespace-nowrap text-soft">
        <IconoMoto className="size-4" />
        {/* Narrow columns keep only the motorbike; the words stay for screen readers. */}
        <span className="sr-only @[15rem]:not-sr-only">En camino</span>
      </span>
    )
  }
  return <IconoBolsa className="size-4 text-soft" />
}

/**
 * One order on the Pedidos board (S13, L18), collapsible (artboard 03). Closed it shows what the
 * counter scans for: the pickup time big (or MOSTRADOR), how it leaves, "#41", the name, the payment
 * (icon + words), how many empanadas and the total. Tapping it opens it (phone, the lines with the
 * oven count circled as on the paper comanda, stock warnings, and the actions); tapping again closes
 * it. Dragging the summary moves the order to the next column (see TableroPedidos).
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
  const apagado = cancelado || pedido.estado === 'RETIRADO'
  // Cancelled and delivered orders have no next column, so they do not drag.
  const arrastrable = !apagado
  const mostrarDetalle = abierto && !fantasma

  return (
    <article
      ref={tarjeta}
      aria-labelledby={idTitulo}
      data-pedido={fantasma ? undefined : pedido.id}
      data-estado={fantasma ? undefined : pedido.estado}
      data-abierto={mostrarDetalle || undefined}
      className={cn(
        '@container rounded-panel border bg-panel',
        mostrarDetalle ? 'border-line-strong' : 'border-line',
        cancelado && 'opacity-80',
        // The card keeps its place as a dashed gap while its copy floats (it stays mounted for the drag).
        arrastrandose && 'border-dashed border-line-strong bg-transparent [&>*]:invisible',
        fantasma && 'rotate-[1.5deg] cursor-grabbing border-line-strong shadow-dialog motion-reduce:rotate-0',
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
          'block w-full rounded-panel px-3.5 py-3.5 text-left @[16rem]:px-4 transition-colors duration-150 select-none [-webkit-touch-callout:none] hover:bg-page',
          mostrarDetalle && 'rounded-b-none',
          arrastrable && 'cursor-grab active:cursor-grabbing',
        )}
      >
        <span id={idTitulo} className="flex items-center gap-2">
          <span className="sr-only">Retira </span>
          {pedido.mostrador ? (
            <span className="text-base leading-[1.85rem] font-bold tracking-[0.06em] text-soft">MOSTRADOR</span>
          ) : (
            <span className={cn('dinero text-3xl font-semibold tracking-[-0.02em]', apagado && 'text-soft')}>
              {pedido.retiraA}
            </span>
          )}
          <Modo pedido={pedido} />
          <span className="dinero ml-auto flex shrink-0 items-center gap-1.5 text-sm text-soft">
            <span>
              <span className="sr-only">, pedido </span>#{pedido.numero}
            </span>
            <IconoAbajo
              className={cn('size-4 motion-safe:transition-transform motion-safe:duration-150', mostrarDetalle && 'rotate-180')}
            />
          </span>
        </span>
        {nombre && <span className="mt-0.5 block truncate font-medium">{nombre}</span>}
        <span className="mt-3 flex flex-wrap items-center gap-x-2 gap-y-1 text-sm">
          <PastillaPago pago={pedido.pago} medio={pedido.medioPago} />
          {/* Count and total stay together; a narrow column drops them under the payment, right-aligned. */}
          <span className="dinero ml-auto inline-flex items-center gap-2 whitespace-nowrap">
            <span className="inline-flex items-center gap-1 text-soft">
              <IconoProductos className="size-4" />
              {pedido.cantidadEmpanadas}
              <span className="sr-only"> {pedido.cantidadEmpanadas === 1 ? 'empanada' : 'empanadas'}</span>
            </span>
            <span className="font-semibold" title={combos ? `Se aplicó: ${combos}` : undefined}>
              {formatPesos(pedido.total)}
            </span>
          </span>
        </span>
      </button>

      {mostrarDetalle && (
        <div id={idDetalle} className="border-t border-line px-3.5 pb-3.5 @[16rem]:px-4">
          {telefono ? (
            <a
              href={`tel:${telefono.replace(/[^\d+]/g, '')}`}
              className="dinero inline-flex min-h-11 items-center gap-2 font-medium text-accent underline-offset-[3px] hover:underline"
            >
              <IconoTelefono className="size-4.5" />
              {telefono}
            </a>
          ) : (
            <div className="h-3" />
          )}

          <ul className="mb-2.5 grid gap-2" aria-label="Gustos; el número en círculo va al horno">
            {renglones.map((r) => (
              <li key={r.clave} className="grid grid-cols-[1.75rem_minmax(0,1fr)] items-center gap-2" title={r.nombre}>
                <span
                  className={cn(
                    'dinero grid size-6.5 place-items-center text-sm font-semibold',
                    r.horno && 'rounded-full border-[1.5px] border-ink',
                  )}
                >
                  {r.cantidad}
                </span>
                <span className="min-w-0 truncate">
                  {r.gusto} <span className="text-soft">· {r.horno ? 'horno' : 'frita'}</span>
                </span>
              </li>
            ))}
          </ul>

          {combos && <p className="mb-2.5 text-xs text-soft">Combos: {combos}</p>}

          {pedido.avisosStock.length > 0 && (
            <div
              role="note"
              data-avisos-stock
              className="mb-3 flex items-start gap-2 rounded-control bg-accent-wash px-2.5 py-2 text-sm font-medium text-accent"
            >
              <IconoAlerta className="mt-0.5 size-4" />
              <ul className="min-w-0 space-y-0.5">
                {pedido.avisosStock.map((texto) => (
                  <li key={texto}>{texto}</li>
                ))}
              </ul>
            </div>
          )}

          <AccionesPedido pedido={pedido} onImprimir={onImprimir} />
        </div>
      )}
    </article>
  )
}
