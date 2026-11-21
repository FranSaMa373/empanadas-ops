import { useId } from 'react'
import { cn } from '../../../shared/lib/cn'
import { formatPesos } from '../../../shared/lib/dinero'
import { IconoAlerta } from '../../../shared/ui/icons'
import { Tooltip } from '../../../shared/ui/Tooltip'
import { AccionesPedido } from './AccionesPedido'
import type { PedidoVista } from './comandasApi'
import { textoCombos } from './comandasVista'
import { PastillaPago } from './Pastillas'
import { renglonesCortos } from './tableroVista'

type Props = {
  pedido: PedidoVista
  /** Prints the order's comanda (again, or for the first time while it waits in Tomado). */
  onImprimir?: (pedidoId: number) => void
}

/**
 * One order on the Pedidos board (S13, L18), compact: the pickup time or MOSTRADOR big (what
 * matters at the counter) with "#41", name and phone, short lines "3× Carne · horno" (the oven count
 * circled, as on the paper comanda; fried plain), the total with the payment pill and, when printing
 * went over stock, a warning icon with the warnings as its tooltip. Then one primary action that
 * moves it to the next column and the secondary actions as icons.
 */
export function TarjetaPedido({ pedido, onImprimir }: Props) {
  const idTitulo = useId()
  const renglones = renglonesCortos(pedido.lineas)
  const combos = textoCombos(pedido.combos)
  const contacto = [pedido.nombre?.trim(), pedido.telefono?.trim()].filter(Boolean).join(' · ')
  return (
    <article
      aria-labelledby={idTitulo}
      data-pedido={pedido.id}
      data-estado={pedido.estado}
      className={cn(
        'flex flex-col gap-1.5 rounded-panel border border-line bg-panel p-2.5',
        pedido.estado === 'CANCELADO' && 'opacity-80',
      )}
    >
      <h3 id={idTitulo} className="flex items-baseline justify-between gap-2 leading-none">
        <span className="min-w-0">
          <span className="sr-only">Retira </span>
          {pedido.mostrador ? (
            <span className="text-lg font-bold tracking-wide">MOSTRADOR</span>
          ) : (
            <span className="dinero text-2xl font-bold tracking-tight">{pedido.retiraA}</span>
          )}
        </span>
        <span className="dinero shrink-0 text-sm font-semibold text-soft">
          <span className="sr-only">, pedido </span>#{pedido.numero}
        </span>
      </h3>
      {contacto && <p className="truncate text-sm font-semibold">{contacto}</p>}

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

      <div className="flex flex-wrap items-center gap-x-2 gap-y-1 border-t border-line pt-1.5">
        <span className="dinero font-semibold" title={combos ? `Se aplicó: ${combos}` : undefined}>
          {formatPesos(pedido.total)}
        </span>
        <PastillaPago pago={pedido.pago} medio={pedido.medioPago} />
        {pedido.avisosStock.length > 0 && (
          <span className="ml-auto">
            <Tooltip texto={pedido.avisosStock.join(' ')} alinear="fin">
              <span
                role="img"
                tabIndex={0}
                data-avisos-stock
                aria-label={`Avisos de stock: ${pedido.avisosStock.join(' ')}`}
                className="inline-flex size-6 items-center justify-center rounded-control text-accent"
              >
                <IconoAlerta className="size-4.5" />
              </span>
            </Tooltip>
          </span>
        )}
      </div>

      <AccionesPedido pedido={pedido} onImprimir={onImprimir} />
    </article>
  )
}
