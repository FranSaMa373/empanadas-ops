import { Link } from 'react-router'
import { formatPesos } from '../../shared/lib/dinero'
import { formatFecha } from '../../shared/lib/fechas'
import { mensajeDeError } from '../../shared/lib/errores'
import { cn } from '../../shared/lib/cn'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { Card } from '../../shared/ui/Card'
import { EmptyState } from '../../shared/ui/EmptyState'
import { PageHeader } from '../../shared/ui/PageHeader'
import type { Compra } from './abastecimientoApi'
import { useAnularCompra, useCompras } from './queries'
import { formatCantidad } from './unidades'

export function ComprasPage() {
  const compras = useCompras()
  const anular = useAnularCompra()

  function handleAnular(compra: Compra) {
    const ok = window.confirm(
      `¿Anular la compra del ${formatFecha(compra.fecha)} por ${formatPesos(compra.totalCentavos)}?\n` +
        'No se borra: queda registrada como anulada y el costo de sus insumos se recalcula.',
    )
    if (ok) anular.mutate(compra.id)
  }

  return (
    <>
      <PageHeader
        title="Compras"
        description="Cada ticket cargado. Las compras no se editan: si hay un error, se anulan y se cargan de nuevo."
        actions={
          <Link
            to="/compras/nueva"
            className="inline-flex min-h-11 items-center rounded-lg bg-brand px-4 text-sm font-medium text-white hover:bg-brand-strong"
          >
            Cargar compra
          </Link>
        }
      />

      {anular.isError && <Alert className="mb-4">{mensajeDeError(anular.error)}</Alert>}

      {compras.isPending ? (
        <p className="text-sm text-muted">Cargando compras…</p>
      ) : compras.isError ? (
        <Alert>{mensajeDeError(compras.error)}</Alert>
      ) : compras.data.length === 0 ? (
        <EmptyState title="Todavía no hay compras cargadas" />
      ) : (
        <ul className="space-y-4">
          {compras.data.map((compra) => (
            <li key={compra.id}>
              <TarjetaCompra
                compra={compra}
                anulando={anular.isPending && anular.variables === compra.id}
                onAnular={() => handleAnular(compra)}
              />
            </li>
          ))}
        </ul>
      )}
    </>
  )
}

type TarjetaProps = {
  compra: Compra
  anulando: boolean
  onAnular: () => void
}

function TarjetaCompra({ compra, anulando, onAnular }: TarjetaProps) {
  return (
    <Card className={cn(compra.anulada && 'opacity-60')}>
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <p className="font-medium">
            {formatFecha(compra.fecha)}
            {compra.proveedor && <span className="text-muted"> · {compra.proveedor}</span>}
          </p>
          <p className="text-xs text-muted">
            {compra.origen === 'ASISTENTE' ? 'Cargada por el asistente' : 'Carga manual'}
            {compra.reemplazaA != null && ' · corrección de una versión anterior'}
          </p>
        </div>

        <div className="flex items-center gap-3">
          {compra.anulada && (
            <span className="rounded-full border border-line px-2 py-0.5 text-xs font-medium text-muted">
              {compra.reemplazadaPor == null ? 'Anulada' : 'Corregida'}
            </span>
          )}
          <p className={cn('text-lg font-semibold tabular-nums', compra.anulada && 'line-through')}>
            {formatPesos(compra.totalCentavos)}
          </p>
        </div>
      </div>

      <ul className="mt-4 divide-y divide-line border-t border-line text-sm">
        {compra.items.map((item) => (
          <li key={item.insumoId} className="flex justify-between gap-4 py-2">
            <span>
              {item.insumoNombre}{' '}
              <span className="text-muted">· {formatCantidad(item.cantidad, item.unidadBase)}</span>
            </span>
            <span className="tabular-nums">{formatPesos(item.costoCentavos)}</span>
          </li>
        ))}
      </ul>

      {!compra.anulada && (
        <div className="mt-4 flex justify-end gap-2">
          <Link
            to={`/compras/${compra.id}/corregir`}
            className="inline-flex min-h-11 items-center rounded-lg border border-line bg-surface px-4 text-sm font-medium hover:bg-canvas"
          >
            Corregir
          </Link>
          <Button variant="ghost" onClick={onAnular} disabled={anulando}>
            {anulando ? 'Anulando…' : 'Anular'}
          </Button>
        </div>
      )}
    </Card>
  )
}
