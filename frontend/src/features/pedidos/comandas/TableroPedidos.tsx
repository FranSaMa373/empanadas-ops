import { useId, useState } from 'react'
import type { PedidoVista } from './comandasApi'
import { Punto } from './Pastillas'
import { repartir, type ColumnaTablero, type TonoColumna } from './tableroVista'
import { TarjetaPedido } from './TarjetaPedido'
import { useRuedaHorizontal } from './useRuedaHorizontal'

type Props = {
  pedidos: readonly PedidoVista[]
  conCancelados: boolean
  onImprimir?: (pedidoId: number) => void
}

const VACIA: Record<ColumnaTablero, string> = {
  TOMADO: 'Nada esperando la impresora.',
  EN_PREPARACION: 'Nada en preparación.',
  PARA_RETIRAR: 'Nada para retirar.',
  RETIRADO: 'Todavía no se retiró ninguno.',
  CANCELADO: 'Ningún cancelado.',
}

/**
 * The Pedidos board (S13, L18): one column per state, left to right Tomado (waiting for the
 * printer), En preparación, Para retirar, Retirado (and Cancelado when asked for). Each column
 * stacks its cards by how soon they are due and scrolls on its own, so the page never grows; the
 * board fills the height left on the page. Four columns fit side by side at 1366×768; a narrower
 * screen scrolls the board sideways (wheel or Shift+wheel, or the keyboard on a focused column);
 * on phones the columns stack.
 */
export function TableroPedidos({ pedidos, conCancelados, onImprimir }: Props) {
  const [tablero, setTablero] = useState<HTMLElement | null>(null)
  useRuedaHorizontal(tablero)
  const columnas = repartir(pedidos, conCancelados)
  return (
    <div
      ref={setTablero}
      data-tablero-pedidos
      className="grid grid-cols-1 gap-3 sm:min-h-0 sm:flex-1 sm:auto-cols-[minmax(14.5rem,1fr)] sm:grid-flow-col sm:grid-cols-none sm:overflow-x-auto sm:overscroll-x-contain"
    >
      {columnas.map((c) => (
        <Columna key={c.id} id={c.id} titulo={c.titulo} tono={c.tono} pedidos={c.pedidos} onImprimir={onImprimir} />
      ))}
    </div>
  )
}

function Columna(props: {
  id: ColumnaTablero
  titulo: string
  tono: TonoColumna
  pedidos: readonly PedidoVista[]
  onImprimir?: (pedidoId: number) => void
}) {
  const idTitulo = useId()
  const { pedidos } = props
  return (
    <section
      aria-labelledby={idTitulo}
      data-columna={props.id}
      className="relative flex min-h-0 min-w-0 flex-col rounded-panel border border-line bg-wash"
    >
      <h2 id={idTitulo} className="flex items-center gap-2 px-3 py-2 text-sm font-semibold">
        <Punto tono={props.tono} className="size-2.5" />
        <span className="min-w-0 flex-1 truncate">{props.titulo}</span>
        <span
          data-cuenta
          aria-hidden="true"
          className="dinero min-w-6 rounded-full bg-panel px-1.5 text-center text-xs font-semibold text-soft"
        >
          {pedidos.length}
        </span>
        <span className="sr-only">: {pedidos.length === 1 ? '1 pedido' : `${pedidos.length} pedidos`}</span>
      </h2>
      {pedidos.length === 0 ? (
        <p className="px-3 pb-3 text-sm text-soft">{VACIA[props.id]}</p>
      ) : (
        // Focusable so the keyboard can scroll it (arrows, Page Up/Down); Tab into a card also brings it into view.
        // `relative` makes it the containing block of the cards' sr-only text, so text far down a
        // column is clipped by the column instead of making the page taller.
        <ul
          tabIndex={0}
          aria-labelledby={idTitulo}
          data-lista-columna
          className="relative min-h-0 flex-1 space-y-2 overflow-y-auto overscroll-y-contain px-2 pb-2"
        >
          {pedidos.map((pedido) => (
            <li key={pedido.id}>
              <TarjetaPedido pedido={pedido} onImprimir={props.onImprimir} />
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
