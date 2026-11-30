import { useQueryClient } from '@tanstack/react-query'
import { useId, useState } from 'react'
import { useEnLinea } from '../../../app/useConexion'
import { cn } from '../../../shared/lib/cn'
import { Alert } from '../../../shared/ui/Alert'
import { Button } from '../../../shared/ui/Button'
import { IconoCerrar, IconoSoltar } from '../../../shared/ui/icons'
import type { PedidoVista } from './comandasApi'
import { tituloPedido } from './comandasVista'
import { Punto } from './Pastillas'
import {
  descartarRechazo,
  encolarMovimiento,
  hayQueEncolar,
  MENSAJE_PRIMERA_IMPRESION,
  useRechazosPendientes,
} from './movimientosPendientes'
import { avisoDeMovimiento, useMoverPedido } from './queries'
import { COLUMNAS, planMovimiento, repartir, type ColumnaTablero, type Movimiento } from './tableroVista'
import { TarjetaPedido } from './TarjetaPedido'
import { ContextoArrastre, useArrastrePedido, type Arrastre } from './useArrastrePedido'
import { useRuedaHorizontal } from './useRuedaHorizontal'

type Props = {
  pedidos: readonly PedidoVista[]
  conCancelados: boolean
  onImprimir?: (pedidoId: number) => void
}

const titulos = Object.fromEntries(COLUMNAS.map((c) => [c.id, c.titulo])) as Record<ColumnaTablero, string>

const VACIA: Record<ColumnaTablero, string> = {
  TOMADO: 'Nada por imprimir.',
  EN_PREPARACION: 'Nada en preparación.',
  PARA_RETIRAR: 'Nada por retirar.',
  RETIRADO: 'Nada entregado.',
  CANCELADO: 'Ningún cancelado.',
}

/** What the drop hint says the move will do. */
const AL_SOLTAR: Record<Exclude<Movimiento, 'volver'>, (numero: number) => string> = {
  imprimir: (n) => `Soltá para imprimir #${n}`,
  preparar: (n) => `Soltá para pasar #${n} a En preparación`,
  listo: (n) => `Soltá para marcar #${n} como listo`,
  retirado: (n) => `Soltá para marcar #${n} como entregado`,
}

/**
 * The hint of a move: going back names the column it returns to; a move of several columns names
 * where it ends (and that it prints first, when it does).
 */
function alSoltar(pasos: readonly Movimiento[], numero: number, destino: ColumnaTablero): string {
  const [primero] = pasos
  if (primero === 'volver') return `Soltá para volver #${numero} a ${titulos[destino]}`
  if (pasos.length === 1) return AL_SOLTAR[primero](numero)
  return primero === 'imprimir'
    ? `Soltá para imprimir #${numero} y pasarlo a ${titulos[destino]}`
    : `Soltá para pasar #${numero} a ${titulos[destino]}`
}

/**
 * The Pedidos board (S13, L18), a kanban pipeline that takes most of the page: Pendiente (waiting
 * for the printer) → En preparación → Para retirar / En camino → Entregado (and Cancelado when asked
 * for). Cards are collapsed by default; tapping one opens it, tapping again closes it. Dragging a
 * card to any other column forward or back moves it there (S8, L8) by chaining the one-step moves
 * (prints it from Pendiente the first time, marks it ready, hands it over, or takes it back), never
 * out of Entregado or Cancelado (S2) and never onto Cancelado (that keeps its confirmation button).
 * The buttons inside an open card move it one step, for the keyboard. Each column scrolls on its
 * own; a narrow screen scrolls the board sideways; on phones the columns stack.
 * Offline, moves are queued and sent when the connection returns (S5, movimientosPendientes); a
 * move that would print first is refused with MENSAJE_PRIMERA_IMPRESION, and a queued move the
 * server refused later shows here, with the order and the server's message.
 */
export function TableroPedidos({ pedidos, conCancelados, onImprimir }: Props) {
  const [tablero, setTablero] = useState<HTMLElement | null>(null)
  const [abiertos, setAbiertos] = useState<ReadonlySet<number>>(() => new Set())
  const [rechazo, setRechazo] = useState<string | null>(null)
  const idPista = useId()
  const mover = useMoverPedido()
  const queryClient = useQueryClient()
  const enLinea = useEnLinea()
  const rechazosPendientes = useRechazosPendientes()
  useRuedaHorizontal(tablero)

  // Offline, a move that prints first is not taken (S5): printing needs the server.
  const destinoValido = (a: Arrastre, destino: ColumnaTablero) => {
    const pasos = planMovimiento(a.origen, destino, Boolean(a.pedido.impresoEn))
    return pasos !== null && (!pasos.includes('imprimir') || (onImprimir !== undefined && enLinea))
  }

  const { arrastre, iniciar, fantasma } = useArrastrePedido(tablero, (pedido, origen, destino) => {
    const pasos = planMovimiento(origen, destino, Boolean(pedido.impresoEn))
    if (!pasos) {
      setRechazo(
        origen === 'RETIRADO' || origen === 'CANCELADO'
          ? `El pedido ${tituloPedido(pedido)} ya está en ${titulos[origen]} y no se mueve.`
          : `Para cancelar el pedido ${tituloPedido(pedido)}, abrilo y tocá Cancelar.`,
      )
      return
    }
    if (pasos.includes('imprimir') && !onImprimir) {
      setRechazo('La impresión no está disponible en esta pantalla.')
      return
    }
    if (pasos.includes('imprimir') && !enLinea) {
      setRechazo(MENSAJE_PRIMERA_IMPRESION)
      return
    }
    setRechazo(null)
    mover.reset()
    // Offline (or with earlier offline moves still to send) the move is queued and shows at once (S5).
    if (!pasos.includes('imprimir') && hayQueEncolar()) {
      encolarMovimiento(pedido, pasos, queryClient)
      return
    }
    // Printing alone stays the card's "Imprimir"; longer moves await the print before going on.
    if (pasos.length === 1 && pasos[0] === 'imprimir') onImprimir?.(pedido.id)
    else mover.mutate({ id: pedido.id, pasos, destino })
  })

  function alternar(id: number) {
    setAbiertos((actual) => {
      const nuevo = new Set(actual)
      if (nuevo.has(id)) nuevo.delete(id)
      else nuevo.add(id)
      return nuevo
    })
  }

  const columnas = repartir(pedidos, conCancelados)
  const error = rechazo ?? (mover.isError ? avisoDeMovimiento(mover.error) : null)

  return (
    <ContextoArrastre.Provider value={iniciar}>
      <p id={idPista} className="sr-only">
        Tocá para ver el detalle y las acciones; arrastrá para pasarlo a otra columna.
      </p>
      {rechazosPendientes.map((r) => (
        <Alert key={r.clave} data-rechazo-pendiente className="mb-3 flex items-start gap-2">
          <span className="min-w-0 flex-1">
            El cambio del pedido {r.titulo} hecho sin conexión no se aplicó: {r.mensaje}
          </span>
          <Button
            variant="ghost"
            icono
            className="-my-1 shrink-0 text-current"
            aria-label="Descartar aviso"
            onClick={() => descartarRechazo(r.clave)}
          >
            <IconoCerrar className="size-5" />
          </Button>
        </Alert>
      ))}
      {error && (
        <Alert className="mb-3 flex items-start gap-2">
          <span className="min-w-0 flex-1">{error}</span>
          <Button
            variant="ghost"
            icono
            className="-my-1 shrink-0 text-current"
            aria-label="Descartar aviso"
            onClick={() => {
              setRechazo(null)
              mover.reset()
            }}
          >
            <IconoCerrar className="size-5" />
          </Button>
        </Alert>
      )}
      <div
        ref={setTablero}
        data-tablero-pedidos
        data-arrastrando={arrastre ? '' : undefined}
        className="grid grid-cols-1 gap-4 sm:min-h-0 sm:flex-1 sm:auto-cols-[minmax(13rem,1fr)] sm:grid-flow-col sm:grid-cols-none sm:overflow-x-auto sm:overscroll-x-contain"
      >
        {columnas.map((c) => (
          <Columna
            key={c.id}
            id={c.id}
            titulo={c.titulo}
            pedidos={c.pedidos}
            onImprimir={onImprimir}
            abiertos={abiertos}
            onAlternar={alternar}
            arrastre={arrastre}
            acepta={arrastre !== null && destinoValido(arrastre, c.id)}
            idPista={idPista}
          />
        ))}
      </div>

      {arrastre && (
        <div
          ref={fantasma}
          aria-hidden="true"
          data-fantasma-pedido
          className="pointer-events-none fixed top-0 left-0 z-50"
          style={{ width: arrastre.ancho, transform: `translate(${arrastre.x}px, ${arrastre.y}px)` }}
        >
          <TarjetaPedido pedido={arrastre.pedido} abierto={false} onAlternar={() => {}} fantasma />
        </div>
      )}
    </ContextoArrastre.Provider>
  )
}

function Columna(props: {
  id: ColumnaTablero
  titulo: string
  pedidos: readonly PedidoVista[]
  onImprimir?: (pedidoId: number) => void
  abiertos: ReadonlySet<number>
  onAlternar: (id: number) => void
  arrastre: Arrastre | null
  /** A card is being dragged and this column takes it. */
  acepta: boolean
  idPista: string
}) {
  const idTitulo = useId()
  const { pedidos, arrastre, acepta } = props
  const esOrigen = arrastre?.origen === props.id
  const encima = arrastre?.sobre === props.id
  const pasos = acepta && arrastre ? planMovimiento(arrastre.origen, props.id, Boolean(arrastre.pedido.impresoEn)) : null
  return (
    <section
      aria-labelledby={idTitulo}
      data-columna={props.id}
      className={cn(
        'relative flex min-h-0 min-w-0 flex-col rounded-panel px-1 pb-2 motion-safe:transition-[opacity,box-shadow,background-color] motion-safe:duration-150',
        arrastre && !acepta && !esOrigen && 'opacity-55',
        acepta && encima && 'bg-wash shadow-[inset_0_0_0_2px_var(--color-bordo)]',
      )}
    >
      <h2 id={idTitulo} className="flex h-11 shrink-0 items-center gap-2 px-1.5 text-base font-semibold">
        <Punto columna={props.id} />
        <span className="min-w-0 truncate">{props.titulo}</span>
        <span data-cuenta aria-hidden="true" className="dinero font-medium text-soft">
          {pedidos.length}
        </span>
        <span className="sr-only">: {pedidos.length === 1 ? '1 pedido' : `${pedidos.length} pedidos`}</span>
      </h2>
      {pasos && arrastre && (
        <p className="mx-1.5 mb-2 flex items-center gap-1.5 text-sm font-semibold text-bordo">
          <IconoSoltar className="size-4.5" />
          {alSoltar(pasos, arrastre.pedido.numero, props.id)}
        </p>
      )}
      {acepta && (
        <div
          aria-hidden="true"
          data-ranura
          className="mx-1 mb-2.5 h-14 shrink-0 rounded-panel border-2 border-dashed border-bordo bg-panel sm:h-26"
        />
      )}
      {pedidos.length === 0 ? (
        !acepta && <p className="px-1.5 pb-3 text-sm text-soft">{VACIA[props.id]}</p>
      ) : (
        // Focusable so the keyboard can scroll it (arrows, Page Up/Down); Tab into a card also brings it into view.
        // `relative` makes it the containing block of the cards' sr-only text, so text far down a
        // column is clipped by the column instead of making the page taller.
        <ul
          tabIndex={0}
          aria-labelledby={idTitulo}
          data-lista-columna
          className="relative min-h-0 flex-1 space-y-2.5 overflow-y-auto overscroll-y-contain p-0.5"
        >
          {pedidos.map((pedido) => (
            <li key={pedido.id}>
              <TarjetaPedido
                pedido={pedido}
                onImprimir={props.onImprimir}
                abierto={props.abiertos.has(pedido.id)}
                onAlternar={() => props.onAlternar(pedido.id)}
                arrastrandose={arrastre?.pedido.id === pedido.id}
                idPista={props.idPista}
              />
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
