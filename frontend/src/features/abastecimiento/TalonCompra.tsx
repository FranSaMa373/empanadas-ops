import { useId, useState } from 'react'
import { formatPesos } from '../../shared/lib/dinero'
import { formatFecha } from '../../shared/lib/fechas'
import { cn } from '../../shared/lib/cn'
import { Button, ButtonLink } from '../../shared/ui/Button'
import { IconoAbajo, IconoAnular, IconoCopias, IconoEditar } from '../../shared/ui/icons'
import type { Compra } from './abastecimientoApi'
import { formatCantidad } from './unidades'

/** "N.º 000123": the serial printed in pad red. */
function NumeroSerie({ id, className }: { id: number; className?: string }) {
  return (
    <p className={cn('cifra font-bold tracking-wide text-serial', className)}>
      N.º {String(id).padStart(6, '0')}
    </p>
  )
}

type Props = {
  compra: Compra
  /** Earlier versions, newest first (what this purchase replaced, and so on back). */
  versiones: Compra[]
  anulando: boolean
  onAnular: () => void
}

/** A purchase as a numbered slip, with its earlier versions as carbon copies underneath. */
export function TalonCompra({ compra, versiones, anulando, onAnular }: Props) {
  const [verVersiones, setVerVersiones] = useState(false)
  const idVersiones = useId()

  // Lines whose cost differs from the version this one replaced get the highlighter.
  const previa = versiones[0]
  const costoPrevio = previa ? new Map(previa.items.map((i) => [i.insumoId, i.costoCentavos])) : null

  return (
    <article aria-label={`Compra número ${compra.id}`}>
      <div
        className={cn(
          'relative rounded-slip border border-rule shadow-slip',
          compra.anulada ? 'bg-paper' : 'bg-sheet',
        )}
      >
        <header className="flex flex-wrap items-start justify-between gap-x-4 gap-y-2 border-b-2 border-dashed border-rule px-4 py-4 sm:px-6">
          <div className="min-w-0">
            <NumeroSerie id={compra.id} className="text-2xl" />
            <p className="mt-1 text-lg font-bold">
              {formatFecha(compra.fecha)}
              {compra.proveedor && <span> · {compra.proveedor}</span>}
            </p>
            <p className="text-base text-soft">
              {compra.origen === 'ASISTENTE' ? 'Cargada por el asistente' : 'Carga manual'}
            </p>
          </div>

          <div className="flex flex-wrap gap-2">
            {versiones.length > 0 && <Etiqueta>Editada</Etiqueta>}
            {compra.anulada && (
              <Etiqueta className="border-danger text-danger">
                <IconoAnular className="size-5" />
                Anulada
              </Etiqueta>
            )}
          </div>
        </header>

        <ul className="px-4 sm:px-6">
          {compra.items.map((item) => {
            const cambio = costoPrevio != null && costoPrevio.get(item.insumoId) !== item.costoCentavos
            return (
              <li
                key={item.insumoId}
                className="flex items-baseline justify-between gap-4 border-b border-rule py-3 last:border-b-0"
              >
                <span className="min-w-0">
                  <span className="block font-semibold">{item.insumoNombre}</span>
                  <span className="dinero block text-base text-soft">{formatCantidad(item.cantidad, item.unidadBase)}</span>
                </span>
                {cambio ? (
                  <mark className="dinero rounded-sm bg-mark px-1.5 font-semibold text-ink">
                    {formatPesos(item.costoCentavos)}
                    <span className="sr-only"> (cambió)</span>
                  </mark>
                ) : (
                  <span className="dinero font-semibold">{formatPesos(item.costoCentavos)}</span>
                )}
              </li>
            )
          })}
        </ul>

        <footer className="border-t-2 border-ink px-4 py-4 sm:px-6">
          <div className="flex items-baseline justify-between gap-4">
            <p className="text-lg font-bold">Total</p>
            <p className={cn('cifra text-3xl font-bold sm:text-4xl', compra.anulada && 'text-soft line-through')}>
              {formatPesos(compra.totalCentavos)}
            </p>
          </div>

          {!compra.anulada && (
            <div className="mt-4 flex flex-wrap gap-2">
              <ButtonLink to={`/compras/${compra.id}/editar`} variant="secondary" className="flex-1 sm:flex-none">
                <IconoEditar />
                Editar
              </ButtonLink>
              <Button variant="danger" className="flex-1 sm:flex-none" onClick={onAnular} disabled={anulando}>
                <IconoAnular />
                {anulando ? 'Anulando…' : 'Anular'}
              </Button>
            </div>
          )}
        </footer>
      </div>

      {versiones.length > 0 && (
        <div className="mt-2">
          <Button
            variant="ghost"
            aria-expanded={verVersiones}
            aria-controls={idVersiones}
            onClick={() => setVerVersiones((v) => !v)}
          >
            <IconoCopias />
            {verVersiones ? 'Ocultar' : 'Ver'} versiones anteriores ({versiones.length})
            <IconoAbajo className={cn('transition-transform duration-200', verVersiones && 'rotate-180')} />
          </Button>

          {verVersiones && (
            <ol id={idVersiones} className="mt-1 animate-aparecer">
              {versiones.map((version, i) => (
                <li key={version.id}>
                  <CopiaCarbon compra={version} posicion={i} />
                </li>
              ))}
            </ol>
          )}
        </div>
      )}
    </article>
  )
}

/** An earlier version: a blue carbon copy, each one a little narrower than the one above. */
function CopiaCarbon({ compra, posicion }: { compra: Compra; posicion: number }) {
  const sangria = `${Math.min(posicion + 1, 4) * 0.5}rem`

  return (
    <div
      style={{ marginInline: sangria }}
      className="mb-1 rounded-b-slip border border-copy-rule bg-copy px-4 py-3 shadow-copy"
    >
      <div className="flex flex-wrap items-baseline justify-between gap-x-4">
        <NumeroSerie id={compra.id} className="text-xl" />
        <p className="text-base font-semibold">
          Versión anterior · {formatFecha(compra.fecha)}
          {compra.proveedor && ` · ${compra.proveedor}`}
        </p>
      </div>

      <ul className="mt-2">
        {compra.items.map((item) => (
          <li
            key={item.insumoId}
            className="flex items-baseline justify-between gap-4 border-b border-copy-rule py-1.5 text-base last:border-b-0"
          >
            <span className="min-w-0">
              {item.insumoNombre} <span className="dinero text-soft">· {formatCantidad(item.cantidad, item.unidadBase)}</span>
            </span>
            <span className="dinero">{formatPesos(item.costoCentavos)}</span>
          </li>
        ))}
      </ul>

      <p className="mt-2 flex items-baseline justify-between gap-4 border-t-2 border-ink pt-2">
        <span className="font-bold">Total</span>
        <span className="cifra text-xl font-bold">{formatPesos(compra.totalCentavos)}</span>
      </p>
    </div>
  )
}

function Etiqueta({ className, children }: { className?: string; children: React.ReactNode }) {
  return (
    <span
      className={cn(
        'inline-flex min-h-8 items-center gap-1.5 rounded-md border border-rule-strong px-2.5 text-base font-semibold',
        className,
      )}
    >
      {children}
    </span>
  )
}
