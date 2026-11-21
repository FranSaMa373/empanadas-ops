import { useId } from 'react'
import { cn } from '../../../shared/lib/cn'
import { formatPesos } from '../../../shared/lib/dinero'
import { IconoAlerta } from '../../../shared/ui/icons'
import { AccionesPedido } from './AccionesPedido'
import type { PedidoLineaVista, PedidoVista } from './comandasApi'
import { textoCombos, textoHornoFritas, tituloPedido } from './comandasVista'
import { PastillaEstado, PastillaPago } from './Pastillas'

type Props = {
  pedido: PedidoVista
  onReimprimir?: (pedidoId: number) => void
}

/**
 * One order on the counter screen: what the printed comanda says (time, number and name, the
 * product grid with oven quantities circled) plus its two states and the big actions.
 */
export function TarjetaPedido({ pedido, onReimprimir }: Props) {
  const idTitulo = useId()
  const terminado = pedido.estado === 'RETIRADO' || pedido.estado === 'CANCELADO'
  const combos = textoCombos(pedido.combos)
  return (
    <article
      aria-labelledby={idTitulo}
      className={cn(
        'flex flex-col gap-3 rounded-panel border bg-panel p-4',
        pedido.estado === 'PARA_RETIRAR' ? 'border-2 border-ok' : 'border-line',
        terminado && 'opacity-80',
      )}
    >
      <header className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <h2 id={idTitulo} className="text-2xl font-semibold tracking-tight break-words">
            {tituloPedido(pedido)}
          </h2>
          <p className="text-sm text-soft">
            Tomado a las <span className="dinero">{pedido.horaPedido}</span>
            {pedido.telefono && <> · Tel. {pedido.telefono}</>}
          </p>
        </div>
        <p className="shrink-0 text-right leading-none">
          <span className="sr-only">Retira: </span>
          {pedido.mostrador ? (
            <span className="text-2xl font-bold tracking-wide">MOSTRADOR</span>
          ) : (
            <span className="dinero text-5xl font-bold tracking-tight">{pedido.retiraA}</span>
          )}
        </p>
      </header>

      <div className="flex flex-wrap gap-2">
        <PastillaEstado estado={pedido.estado} />
        <PastillaPago pago={pedido.pago} medio={pedido.medioPago} />
      </div>

      <p className="text-lg">
        <span className="font-semibold">Cantidad empanadas: {pedido.cantidadEmpanadas}</span>
        <span className="text-soft"> · {textoHornoFritas(pedido.horno, pedido.fritas)}</span>
      </p>

      <GrillaLineas lineas={pedido.lineas} />

      <div className="border-t border-line pt-2">
        <p className="flex items-baseline justify-between gap-3 text-xl font-semibold">
          <span>Total</span>
          <span className="dinero">{formatPesos(pedido.total)}</span>
        </p>
        {combos ? (
          <p className="dinero text-sm text-soft">
            Se aplicó: {combos}
            {pedido.ahorro > 0 && ` · ahorra ${formatPesos(pedido.ahorro)}`}
          </p>
        ) : (
          !pedido.usarCombos && <p className="text-sm text-soft">Sin combo: por unidad</p>
        )}
      </div>

      {pedido.avisosStock.length > 0 && (
        <div className="flex items-start gap-2 rounded-control border border-accent bg-accent-wash px-3 py-2 text-sm text-accent">
          <IconoAlerta className="mt-0.5 size-4.5 shrink-0" />
          <div className="min-w-0">
            <p className="font-semibold">Avisos de stock</p>
            <ul className="list-disc pl-4">
              {pedido.avisosStock.map((aviso) => (
                <li key={aviso}>{aviso}</li>
              ))}
            </ul>
          </div>
        </div>
      )}

      <AccionesPedido pedido={pedido} onReimprimir={onReimprimir} />
    </article>
  )
}

/** Oven quantity circled, as on the paper comanda; blank when that product has none. */
function Horno({ cantidad }: { cantidad: number }) {
  if (cantidad === 0) return null
  return (
    <span className="dinero inline-flex size-8 items-center justify-center rounded-full border-2 border-ink font-bold">
      {cantidad}
    </span>
  )
}

/** The products of the order with an H and an F column, like the comanda grid. */
function GrillaLineas({ lineas }: { lineas: readonly PedidoLineaVista[] }) {
  return (
    <table className="w-full text-lg">
      <caption className="sr-only">Gustos del pedido; el número en círculo va al horno</caption>
      <thead>
        <tr className="text-xs font-semibold tracking-wider text-soft uppercase">
          <th scope="col" className="text-left font-semibold">
            Gusto
          </th>
          <th scope="col" className="w-16 text-center font-semibold">
            Horno
          </th>
          <th scope="col" className="w-16 text-center font-semibold">
            Frita
          </th>
        </tr>
      </thead>
      <tbody>
        {lineas.map((l) => (
          <tr key={l.productoId} className="border-t border-line">
            <th scope="row" className="py-1 text-left font-semibold" title={l.nombre}>
              {l.nombreCorto}
            </th>
            <td className="py-1 text-center">
              <Horno cantidad={l.horno} />
            </td>
            <td className="dinero py-1 text-center font-bold">{l.frita > 0 ? l.frita : ''}</td>
          </tr>
        ))}
      </tbody>
    </table>
  )
}
