import { formatPesos } from '../../../shared/lib/dinero'
import { cn } from '../../../shared/lib/cn'
import type { CotizacionPedido } from '../pedidosApi'
import { IconoImprimir, IconoTilde } from './iconos'
import { plural } from './tomaPedido'

type Props = {
  cantidad: number
  horno: number
  fritas: number
  cotizacion: CotizacionPedido | undefined
  cotizacionFallo: boolean
  sinCombo: boolean
  onSinCombo: (sinCombo: boolean) => void
  /** What still blocks printing; '' = ready. */
  falta: string
  imprimiendo: boolean
  denso: boolean
  onImprimir: () => void
}

const botonChico =
  'inline-flex min-h-12 flex-none items-center justify-center rounded-control border border-line-strong bg-panel px-3 text-[16px] font-semibold transition-colors duration-150 hover:bg-wash'

/** Footer (S1, S12): total, the automatic combo with "Quitar combo", and "Imprimir comanda". */
export function PieToma(props: Props) {
  const { cantidad, horno, fritas, cotizacion, sinCombo, falta, imprimiendo, denso, onImprimir } = props
  const total = cantidad === 0 || !cotizacion ? 0 : sinCombo ? cotizacion.totalPorUnidad : cotizacion.total
  const bloqueado = falta !== '' || imprimiendo
  return (
    <div className={cn('mt-auto flex items-center gap-5 border-t-2 border-ink', denso ? 'pt-1' : 'pt-2')}>
      <div className="min-w-57">
        <span className="text-[16px] font-semibold text-soft">Total</span>
        <strong aria-live="polite" className={cn('dinero block leading-[1.05] font-extrabold', denso ? 'text-[34px]' : 'text-[40px]')}>
          {formatPesos(total)}
        </strong>
        <p className="dinero text-[15px] text-soft">
          {cantidad
            ? `${plural(cantidad, 'empanada')} · ${horno} al horno, ${plural(fritas, 'frita')}`
            : 'El precio sale del catálogo'}
        </p>
      </div>
      <div className="flex min-h-16 flex-1 items-center gap-3 border-l border-line-strong pl-4">
        <Combo {...props} />
      </div>
      <div className="flex items-center gap-3">
        {falta && (
          <p id="toma-falta" className="max-w-57 text-[16px] font-semibold text-accent">
            {falta}
          </p>
        )}
        <button
          type="button"
          aria-disabled={bloqueado}
          aria-describedby={falta ? 'toma-falta' : undefined}
          onClick={() => !bloqueado && onImprimir()}
          className={cn(
            'inline-flex items-center justify-center gap-1.5 rounded-control bg-bordo px-5.5 text-[22px] font-semibold text-white transition-colors duration-150 hover:bg-bordo-strong aria-disabled:cursor-not-allowed aria-disabled:opacity-50',
            denso ? 'min-h-14' : 'min-h-17',
          )}
        >
          <IconoImprimir />
          {imprimiendo ? 'Imprimiendo…' : 'Imprimir comanda'}
          <kbd className="rounded border border-current px-1 text-[14px] font-normal">Ctrl+P</kbd>
        </button>
      </div>
    </div>
  )
}

function Combo({ cantidad, cotizacion, cotizacionFallo, sinCombo, onSinCombo }: Props) {
  if (cantidad === 0) {
    return (
      <Texto l1="Combo automático: se cobra el precio más barato solo" l2="Si un combo conviene, se aplica sin que lo pidan." />
    )
  }
  if (cotizacionFallo && !cotizacion) {
    return <Texto l1="No se pudo calcular el precio" l2="Se calcula igual al guardar el pedido." />
  }
  if (!cotizacion) return <Texto l1="Calculando el precio…" l2="" />
  const nombres = cotizacion.combos.map((c) => (c.veces > 1 ? `${c.nombre} ×${c.veces}` : c.nombre)).join(' + ')
  if (cotizacion.limiteSuperado) {
    return (
      <Texto
        l1="Sin combo: se cobra por unidad"
        l2="El pedido es demasiado grande para buscar combos: se calculó por unidad."
      />
    )
  }
  if (cotizacion.combos.length === 0) {
    return <Texto l1="Sin combo: se cobra por unidad" l2="Ningún combo sale más barato para este pedido." />
  }
  if (!sinCombo) {
    return (
      <>
        <div className="flex-1">
          <p className="dinero flex items-center gap-1.5 font-bold text-ok">
            <IconoTilde />
            Se aplicó: {nombres} · ahorra {formatPesos(cotizacion.ahorro)}
          </p>
          <p className="dinero text-[16px] text-soft">Por unidad saldría {formatPesos(cotizacion.totalPorUnidad)}</p>
        </div>
        <button type="button" className={botonChico} onClick={() => onSinCombo(true)}>
          Quitar combo
        </button>
      </>
    )
  }
  return (
    <>
      <Texto l1="Cobrando por unidad (sacaste el combo)" l2={`Con ${nombres} sería ${formatPesos(cotizacion.total)}`} />
      <button type="button" className={botonChico} onClick={() => onSinCombo(false)}>
        Volver a aplicar combo
      </button>
    </>
  )
}

function Texto({ l1, l2 }: { l1: string; l2: string }) {
  return (
    <div className="flex-1">
      <p className={cn('dinero font-bold')}>{l1}</p>
      {l2 && <p className="dinero text-[16px] text-soft">{l2}</p>}
    </div>
  )
}
