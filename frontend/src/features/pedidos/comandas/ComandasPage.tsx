import { useId, useState } from 'react'
import { mensajeDeError } from '../../../shared/lib/errores'
import { Alert } from '../../../shared/ui/Alert'
import { EmptyState } from '../../../shared/ui/EmptyState'
import { ErrorState } from '../../../shared/ui/ErrorState'
import { Button } from '../../../shared/ui/Button'
import { PageHeader } from '../../../shared/ui/PageHeader'
import { Cargando, Esqueleto } from '../../../shared/ui/Skeleton'
import { HorarioJornadaDialogo } from './HorarioJornadaDialogo'
import { usePedidosDeLaNoche } from './queries'
import { TarjetaPedido } from './TarjetaPedido'

type Props = {
  /** Prints the comanda of that order again; without it the "Reimprimir" button is not shown. */
  onReimprimir?: (pedidoId: number) => void
  /** The owner also gets "Horario de la jornada" (P1); the backend answers 403 to anyone else. */
  esDuenio?: boolean
}

const horaCorta = new Intl.DateTimeFormat('es-AR', { hour: '2-digit', minute: '2-digit', second: '2-digit' })

/**
 * Route /pedidos (S5): tonight's orders on the counter PC, the ones due soonest first (the backend
 * sorts them: active by pickup time, then picked up, then cancelled), refreshed every 10 s.
 */
export function ComandasPage({ onReimprimir, esDuenio = false }: Props) {
  const pedidos = usePedidosDeLaNoche()
  const idOcultar = useId()
  const [ocultarTerminados, setOcultarTerminados] = useState(true)
  const [editandoHorario, setEditandoHorario] = useState(false)

  const todos = pedidos.data ?? []
  const visibles = ocultarTerminados
    ? todos.filter((p) => p.estado !== 'RETIRADO' && p.estado !== 'CANCELADO')
    : todos
  const ocultos = todos.length - visibles.length

  return (
    <>
      <PageHeader
        title="Comandas"
        description="Los pedidos de esta noche: primero los que hay que entregar antes. Se actualiza solo."
        actions={
          <div className="flex flex-wrap items-center gap-3">
            <label htmlFor={idOcultar} className="flex min-h-11 cursor-pointer items-center gap-2 text-base font-semibold">
              <input
                id={idOcultar}
                type="checkbox"
                className="size-5"
                checked={ocultarTerminados}
                onChange={(e) => setOcultarTerminados(e.target.checked)}
              />
              Ocultar retirados y cancelados
            </label>
            {esDuenio && (
              <Button variant="secondary" onClick={() => setEditandoHorario(true)}>
                Horario de la jornada
              </Button>
            )}
          </div>
        }
      />
      {editandoHorario && <HorarioJornadaDialogo onCerrar={() => setEditandoHorario(false)} />}

      {pedidos.isPending ? (
        <Cargando etiqueta="Cargando comandas…">
          <div className="grid gap-3 lg:grid-cols-2 2xl:grid-cols-3">
            <Esqueleto className="h-80 w-full" />
            <Esqueleto className="h-80 w-full" />
          </div>
        </Cargando>
      ) : pedidos.isError ? (
        <ErrorState error={pedidos.error} title="No se pudieron cargar las comandas" onRetry={() => void pedidos.refetch()} />
      ) : (
        <div className="space-y-3">
          {pedidos.isRefetchError && (
            <Alert>
              No se pudo actualizar la lista: {mensajeDeError(pedidos.error)} Se muestra lo último que llegó; se vuelve a
              intentar solo.
            </Alert>
          )}
          <p className="text-sm text-soft">
            {visibles.length === 1 ? '1 pedido' : `${visibles.length} pedidos`}
            {ocultos > 0 && ` (${ocultos} retirados o cancelados ocultos)`} · actualizado a las{' '}
            <span className="dinero">{horaCorta.format(pedidos.dataUpdatedAt)}</span>
          </p>
          {visibles.length === 0 ? (
            <EmptyState title={todos.length === 0 ? 'Todavía no hay pedidos esta noche' : 'No hay pedidos activos'}>
              {todos.length === 0
                ? 'Cuando se tome un pedido aparece acá solo.'
                : 'Todos los pedidos de esta noche ya se retiraron o se cancelaron.'}
            </EmptyState>
          ) : (
            <ul className="grid gap-3 lg:grid-cols-2 2xl:grid-cols-3" aria-label="Pedidos de esta noche">
              {visibles.map((pedido) => (
                <li key={pedido.id} className="min-w-0">
                  <TarjetaPedido pedido={pedido} onReimprimir={onReimprimir} />
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
    </>
  )
}
