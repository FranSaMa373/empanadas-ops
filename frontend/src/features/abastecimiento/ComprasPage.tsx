import { useState } from 'react'
import { formatPesos } from '../../shared/lib/dinero'
import { formatFecha } from '../../shared/lib/fechas'
import { mensajeDeError } from '../../shared/lib/errores'
import { cn } from '../../shared/lib/cn'
import { Alert } from '../../shared/ui/Alert'
import { ButtonLink } from '../../shared/ui/Button'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { IconoCompras, IconoMas } from '../../shared/ui/icons'
import type { Compra } from './abastecimientoApi'
import { useAnularCompra, useCompras } from './queries'
import { TalonCompra } from './TalonCompra'

/** The purchases this one replaced, newest first: follows `reemplazaA` back through every edit. */
function versionesAnteriores(compra: Compra, porId: Map<number, Compra>): Compra[] {
  const versiones: Compra[] = []
  const vistas = new Set([compra.id])
  let actual = compra
  while (actual.reemplazaA != null) {
    const previa = porId.get(actual.reemplazaA)
    if (!previa || vistas.has(previa.id)) break
    versiones.push(previa)
    vistas.add(previa.id)
    actual = previa
  }
  return versiones
}

export function ComprasPage() {
  const compras = useCompras()
  const anular = useAnularCompra()
  const [verAnuladas, setVerAnuladas] = useState(false)

  function handleAnular(compra: Compra) {
    const ok = window.confirm(
      `¿Anular la compra del ${formatFecha(compra.fecha)} por ${formatPesos(compra.totalCentavos)}?\n` +
        'No se borra: queda registrada como anulada y el costo de sus insumos se recalcula.',
    )
    if (ok) anular.mutate(compra.id)
  }

  const todas = compras.data ?? []
  const porId = new Map(todas.map((c) => [c.id, c]))
  // A purchase replaced by an edit is not listed on its own: it lives under the new version.
  const cabezas = todas.filter((c) => c.reemplazadaPor == null)
  const anuladas = cabezas.filter((c) => c.anulada).length
  const visibles = verAnuladas ? cabezas : cabezas.filter((c) => !c.anulada)

  return (
    <>
      <PageHeader
        title="Compras"
        description="Cada ticket cargado. Si hay un error, editá la compra: la versión anterior queda guardada."
        actions={
          <ButtonLink to="/compras/nueva">
            <IconoMas />
            Cargar compra
          </ButtonLink>
        }
      />

      {anular.isError && <Alert className="mb-4">{mensajeDeError(anular.error)}</Alert>}

      {compras.isPending ? (
        <Cargando etiqueta="Cargando compras…">
          <div className="space-y-6">
            {[0, 1].map((i) => (
              <Esqueleto key={i} className="h-64 w-full" />
            ))}
          </div>
        </Cargando>
      ) : compras.isError ? (
        <ErrorState error={compras.error} title="No se pudieron cargar las compras" onRetry={() => void compras.refetch()} />
      ) : cabezas.length === 0 ? (
        <EmptyState
          title="Todavía no hay compras cargadas"
          icon={<IconoCompras className="size-8" />}
          action={
            <ButtonLink to="/compras/nueva">
              <IconoMas />
              Cargar la primera compra
            </ButtonLink>
          }
        >
          Copiá el ticket del mayorista, un renglón por insumo. El costo de cada insumo se actualiza solo.
        </EmptyState>
      ) : (
        <>
          <div className="mb-6 flex max-w-3xl justify-end">
            <InterruptorAnuladas activo={verAnuladas} cantidad={anuladas} onChange={setVerAnuladas} />
          </div>

          {visibles.length === 0 ? (
            <EmptyState title="No hay compras vigentes">
              Todas las compras cargadas están anuladas. Activá “Ver anuladas” para verlas.
            </EmptyState>
          ) : (
            <ul className="max-w-3xl space-y-8">
              {visibles.map((compra) => (
                <li key={compra.id}>
                  <TalonCompra
                    compra={compra}
                    versiones={versionesAnteriores(compra, porId)}
                    anulando={anular.isPending && anular.variables === compra.id}
                    onAnular={() => handleAnular(compra)}
                  />
                </li>
              ))}
            </ul>
          )}
        </>
      )}
    </>
  )
}

type InterruptorProps = { activo: boolean; cantidad: number; onChange: (valor: boolean) => void }

/** On/off switch for the voided purchases, hidden by default. */
function InterruptorAnuladas({ activo, cantidad, onChange }: InterruptorProps) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={activo}
      onClick={() => onChange(!activo)}
      className="inline-flex min-h-11 items-center gap-3 rounded-md px-2 text-base font-semibold hover:bg-copy"
    >
      <span
        aria-hidden="true"
        className={cn(
          'relative h-7 w-12 rounded-full border border-rule-strong transition-colors duration-200',
          activo ? 'bg-carbon' : 'bg-sheet',
        )}
      >
        <span
          className={cn(
            'absolute top-0.5 left-0.5 size-5.5 rounded-full transition-transform duration-200',
            activo ? 'translate-x-5 bg-white' : 'bg-rule-strong',
          )}
        />
      </span>
      Ver anuladas ({cantidad})
    </button>
  )
}
