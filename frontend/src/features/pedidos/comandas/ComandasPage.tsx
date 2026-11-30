import { useId, useState } from 'react'
import { Outlet } from 'react-router'
import { cn } from '../../../shared/lib/cn'
import { formatPesos } from '../../../shared/lib/dinero'
import { mensajeDeError } from '../../../shared/lib/errores'
import { estadoModal } from '../../../shared/lib/useCerrarModal'
import { Alert } from '../../../shared/ui/Alert'
import { ButtonLink } from '../../../shared/ui/Button'
import { ErrorState } from '../../../shared/ui/ErrorState'
import { Cargando, Esqueleto } from '../../../shared/ui/Skeleton'
import { IconoMas } from '../../../shared/ui/icons'
import { AvisoImpreso } from './AvisoImpreso'
import { conMovimientosPendientes, useMovimientosPendientes } from './movimientosPendientes'
import { usePedidosDeLaNoche } from './queries'
import { resumenNoche } from './tableroVista'
import { TableroPedidos } from './TableroPedidos'

type Props = {
  /** Prints the comanda of that order (again); without it "Imprimir" and "Reimprimir" are not shown. */
  onReimprimir?: (pedidoId: number) => void
}

const horaCorta = new Intl.DateTimeFormat('es-AR', { hour: '2-digit', minute: '2-digit', hourCycle: 'h23' })
const fechaCorta = new Intl.DateTimeFormat('es-AR', { weekday: 'short', day: 'numeric', month: 'short' })

/** "Dom 22 nov": the weekday capitalised, without the dots Intl adds. */
function fechaDe(ms: number): string {
  const texto = fechaCorta.format(ms).replace(/[.,]/g, '')
  return texto.charAt(0).toUpperCase() + texto.slice(1)
}

/** One figure of the night inline in the title row (artboard 03): small label over the value. */
function Dato({ etiqueta, valor, alerta }: { etiqueta: string; valor: string; alerta?: boolean }) {
  return (
    <div className="border-l border-line px-3 first:border-l-0 first:pl-0 sm:px-5">
      <dt className="text-xs text-soft">{etiqueta}</dt>
      <dd className={cn('dinero text-base font-semibold tracking-tight sm:text-lg', alerta && 'text-accent')}>{valor}</dd>
    </div>
  )
}

/**
 * Route /pedidos, "Pedidos" (S5, S10, S13, L18): tonight's orders as a board on the counter PC,
 * refreshed every 10 s. Header: title, the "Cancelados" toggle (cancelled orders are hidden by
 * default) and "Tomar pedido", which opens the order screen as a large dialog on top
 * (/pedidos/nuevo); after it prints, "Pedido N° X impreso" shows here. Tonight's figures (Abiertos,
 * Vendido hoy, Por cobrar) are small pills next to the title, so the kanban board takes almost the
 * whole page: from 640px the page is exactly the window tall and only the columns scroll.
 */
export function ComandasPage({ onReimprimir }: Props) {
  const pedidos = usePedidosDeLaNoche()
  const idCancelados = useId()
  const [conCancelados, setConCancelados] = useState(false)
  // Moves made offline and not sent yet already show where they go (S5).
  const todos = conMovimientosPendientes(pedidos.data ?? [], useMovimientosPendientes())
  const cancelados = todos.filter((p) => p.estado === 'CANCELADO').length
  const resumen = resumenNoche(todos)

  return (
    <div className="flex flex-col sm:h-[calc(100dvh-6.5rem)] sm:min-h-[30rem] lg:h-[calc(100dvh-6rem)]">
      {/* From 1024px the shell's top bar already shows "Atención / Pedidos"; phones get the title here. */}
      <h1 className="mb-2 text-xl font-semibold tracking-tight lg:sr-only">Pedidos</h1>
      <section aria-label="Resumen del turno" className="mb-4 flex flex-wrap items-center gap-x-6 gap-y-3">
        {pedidos.data && (
          <>
            <p className="text-sm whitespace-nowrap text-soft">
              {fechaDe(pedidos.dataUpdatedAt)} · <span className="sr-only">actualizado a las </span>
              <b className="dinero font-semibold text-ink">{horaCorta.format(pedidos.dataUpdatedAt)}</b>
            </p>
            <dl data-kpis-pedidos className="flex w-full sm:w-auto">
              <Dato etiqueta="Abiertos" valor={String(resumen.abiertos)} />
              <Dato etiqueta="Vendido hoy" valor={formatPesos(resumen.vendido)} />
              <Dato etiqueta="Por cobrar" valor={formatPesos(resumen.porCobrar)} alerta={resumen.porCobrar > 0} />
            </dl>
          </>
        )}
        <div className="flex w-full items-center gap-3 sm:ml-auto sm:w-auto">
          <button
            type="button"
            role="switch"
            id={idCancelados}
            aria-checked={conCancelados}
            onClick={() => setConCancelados((v) => !v)}
            className="inline-flex min-h-11 shrink-0 cursor-pointer items-center gap-2.5 rounded-control border border-line-strong bg-panel px-3 font-medium transition-colors duration-150 hover:bg-wash"
          >
            <span
              aria-hidden="true"
              className={cn(
                'relative h-4.5 w-8 shrink-0 rounded-full transition-colors duration-150',
                conCancelados ? 'bg-bordo' : 'bg-line-strong',
              )}
            >
              <span
                className={cn(
                  'absolute top-0.5 left-0.5 size-3.5 rounded-full bg-panel transition-transform duration-150',
                  conCancelados && 'translate-x-3.5',
                )}
              />
            </span>
            Cancelados
            {cancelados > 0 && <span className="dinero text-soft">{cancelados}</span>}
          </button>
          <ButtonLink to="/pedidos/nuevo" state={estadoModal} className="flex-1 sm:flex-none">
            <IconoMas className="size-4.5" />
            Tomar pedido
          </ButtonLink>
        </div>
      </section>

      <div className="mb-3 empty:hidden">
        <AvisoImpreso />
      </div>

      {pedidos.isPending ? (
        <Cargando etiqueta="Cargando pedidos…">
          <div className="grid gap-3 sm:grid-cols-4">
            <Esqueleto className="h-80 w-full" />
            <Esqueleto className="h-80 w-full" />
            <Esqueleto className="h-80 w-full" />
            <Esqueleto className="h-80 w-full" />
          </div>
        </Cargando>
      ) : pedidos.isError ? (
        <ErrorState error={pedidos.error} title="No se pudieron cargar los pedidos" onRetry={() => void pedidos.refetch()} />
      ) : (
        <>
          {pedidos.isRefetchError && (
            <Alert className="mb-3">
              No se pudo actualizar la lista: {mensajeDeError(pedidos.error)} Se muestra lo último que llegó; se vuelve a
              intentar solo.
            </Alert>
          )}
          <TableroPedidos pedidos={todos} conCancelados={conCancelados} onImprimir={onReimprimir} />
        </>
      )}

      {/* /pedidos/nuevo renders the "Tomar pedido" dialog here. */}
      <Outlet />
    </div>
  )
}
