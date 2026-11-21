import { useId, useState } from 'react'
import { Outlet } from 'react-router'
import { formatPesos } from '../../../shared/lib/dinero'
import { mensajeDeError } from '../../../shared/lib/errores'
import { estadoModal } from '../../../shared/lib/useCerrarModal'
import { Alert } from '../../../shared/ui/Alert'
import { ButtonLink } from '../../../shared/ui/Button'
import { ErrorState } from '../../../shared/ui/ErrorState'
import { IconoAlerta, IconoMoneda, IconoReloj } from '../../../shared/ui/icons'
import { GrillaKpis, Kpi } from '../../../shared/ui/Kpi'
import { PageHeader } from '../../../shared/ui/PageHeader'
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

const horaCorta = new Intl.DateTimeFormat('es-AR', { hour: '2-digit', minute: '2-digit', second: '2-digit' })

/**
 * Route /pedidos, "Pedidos" (S5, S10, S13, L18): tonight's orders as a board on the counter PC,
 * refreshed every 10 s. Header: title, the "Cancelados" toggle (cancelled orders are hidden by
 * default) and "Tomar pedido", which opens the order screen as a large dialog on top
 * (/pedidos/nuevo); after it prints, "Pedido N° X impreso" shows here. Then three KPI tiles computed
 * from tonight's list (Abiertos, Vendido hoy, Por cobrar) and the board, which takes the rest of the
 * height: from 640px the page is exactly the window tall and only the columns scroll.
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
      <PageHeader
        title="Pedidos"
        actions={
          <div className="flex flex-wrap items-center gap-3">
            <label
              htmlFor={idCancelados}
              className="flex min-h-11 cursor-pointer items-center gap-2 text-base font-semibold"
            >
              <input
                id={idCancelados}
                type="checkbox"
                className="size-5"
                checked={conCancelados}
                onChange={(e) => setConCancelados(e.target.checked)}
              />
              Cancelados{cancelados > 0 && <span className="dinero text-soft">({cancelados})</span>}
            </label>
            <ButtonLink to="/pedidos/nuevo" state={estadoModal} className="min-h-12 px-5 text-lg sm:min-h-12">
              <IconoImprimir className="size-5.5" />
              Tomar pedido
            </ButtonLink>
          </div>
        }
      />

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
          <div data-kpis-pedidos>
            <GrillaKpis columnas={3}>
              <Kpi
                etiqueta="Abiertos"
                valor={String(resumen.abiertos)}
                icono={<IconoReloj className="size-4.5" />}
                detalle={
                  <>
                    Actualizado a las <span className="dinero">{horaCorta.format(pedidos.dataUpdatedAt)}</span>
                  </>
                }
              />
              <Kpi
                etiqueta="Vendido hoy"
                valor={formatPesos(resumen.vendido)}
                icono={<IconoMoneda className="size-4.5" />}
                detalle="Sin los cancelados"
              />
              <Kpi
                etiqueta="Por cobrar"
                valor={formatPesos(resumen.porCobrar)}
                icono={<IconoAlerta className="size-4.5" />}
                detalle="Pedidos sin pagar, sin los cancelados"
              />
            </GrillaKpis>
          </div>
          <TableroPedidos pedidos={todos} conCancelados={conCancelados} onImprimir={onReimprimir} />
        </>
      )}

      {/* /pedidos/nuevo renders the "Tomar pedido" dialog here. */}
      <Outlet />
    </div>
  )
}
