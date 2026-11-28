import { useId, useState } from 'react'
import { Outlet } from 'react-router'
import { formatPesos } from '../../../shared/lib/dinero'
import { mensajeDeError } from '../../../shared/lib/errores'
import { estadoModal } from '../../../shared/lib/useCerrarModal'
import { Alert } from '../../../shared/ui/Alert'
import { ButtonLink } from '../../../shared/ui/Button'
import { ErrorState } from '../../../shared/ui/ErrorState'
import { Cargando, Esqueleto } from '../../../shared/ui/Skeleton'
import { IconoImprimir } from '../toma/iconos'
import { AvisoImpreso } from './AvisoImpreso'
import { usePedidosDeLaNoche } from './queries'
import { resumenNoche } from './tableroVista'
import { TableroPedidos } from './TableroPedidos'

type Props = {
  /** Prints the comanda of that order (again); without it "Imprimir" and "Reimprimir" are not shown. */
  onReimprimir?: (pedidoId: number) => void
}

const horaCorta = new Intl.DateTimeFormat('es-AR', { hour: '2-digit', minute: '2-digit' })

/** One small figure of the night next to the title: context, not the focus of the page. */
function Dato({ etiqueta, valor, alerta }: { etiqueta: string; valor: string; alerta?: boolean }) {
  return (
    <span className="inline-flex items-baseline gap-1.5 rounded-full border border-line bg-panel px-2.5 py-0.5">
      <span className="text-soft">{etiqueta}</span>
      <span className={alerta ? 'dinero font-semibold text-accent' : 'dinero font-semibold'}>{valor}</span>
    </span>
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
  const todos = pedidos.data ?? []
  const cancelados = todos.filter((p) => p.estado === 'CANCELADO').length
  const resumen = resumenNoche(todos)

  return (
    <div className="flex flex-col sm:h-[calc(100dvh-6.5rem)] sm:min-h-[30rem] lg:h-[calc(100dvh-6rem)]">
      <header className="mb-3 flex flex-wrap items-center gap-x-4 gap-y-2">
        <h1 className="text-xl font-semibold tracking-tight">Pedidos</h1>
        {pedidos.data && (
          <p data-kpis-pedidos className="flex flex-wrap items-center gap-1.5 text-xs">
            <Dato etiqueta="Abiertos" valor={String(resumen.abiertos)} />
            <Dato etiqueta="Vendido hoy" valor={formatPesos(resumen.vendido)} />
            <Dato etiqueta="Por cobrar" valor={formatPesos(resumen.porCobrar)} alerta={resumen.porCobrar > 0} />
            <span className="text-soft">
              act. <span className="dinero">{horaCorta.format(pedidos.dataUpdatedAt)}</span>
            </span>
          </p>
        )}
        <div className="ml-auto flex flex-wrap items-center gap-3">
          <label htmlFor={idCancelados} className="flex min-h-11 cursor-pointer items-center gap-2 text-sm font-semibold">
            <input
              id={idCancelados}
              type="checkbox"
              className="size-4.5"
              checked={conCancelados}
              onChange={(e) => setConCancelados(e.target.checked)}
            />
            Cancelados{cancelados > 0 && <span className="dinero text-soft">({cancelados})</span>}
          </label>
          <ButtonLink to="/pedidos/nuevo" state={estadoModal}>
            <IconoImprimir className="size-5" />
            Tomar pedido
          </ButtonLink>
        </div>
      </header>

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
