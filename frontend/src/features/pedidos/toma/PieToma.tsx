import { formatPesos } from '../../../shared/lib/dinero'
import { AccionFila } from '../../../shared/ui/AccionFila'
import { Button } from '../../../shared/ui/Button'
import { IconoCerrar, IconoReactivar } from '../../../shared/ui/icons'
import type { CotizacionPedido } from '../pedidosApi'
import { IconoSiguiente, IconoTilde } from './iconos'
import { nombresCombos, totalCobrado } from './tomaPedido'

type Props = {
  cantidad: number
  cotizacion: CotizacionPedido | undefined
  cotizacionFallo: boolean
  sinCombo: boolean
  onSinCombo: (sinCombo: boolean) => void
  /** What still blocks going on to step 2; '' = ready. */
  falta: string
  onSiguiente: () => void
}

/**
 * Footer of step 1 (S1, S12, L14): total, the automatic combo with its quiet "Quitar combo" toggle,
 * and "Siguiente" (blocked until there is at least one empanada). Always visible below the grid (S11).
 */
export function PieToma(props: Props) {
  const { cantidad, cotizacion, sinCombo, falta, onSiguiente } = props
  const total = totalCobrado(cantidad, cotizacion, sinCombo)
  const bloqueado = falta !== ''
  return (
    <div data-pie-toma className="mt-auto flex flex-wrap items-center gap-x-5 gap-y-2 border-t border-line pt-2.5">
      <div>
        <span className="block text-xs font-semibold text-soft">Total</span>
        <strong aria-live="polite" className="dinero block text-3xl leading-tight font-bold tracking-tight">
          {formatPesos(total)}
        </strong>
      </div>
      <div className="flex min-w-0 flex-1 items-center gap-1 text-sm">
        <Combo {...props} />
      </div>
      {/* S14 of ajustes-pedidos: why it is blocked shows on phones too, one short line above the button. */}
      <div className="flex flex-wrap items-center gap-x-3 gap-y-1 max-sm:basis-full">
        {falta && (
          <p id="toma-falta" className="min-w-0 truncate text-sm text-soft max-sm:basis-full">
            {falta}
          </p>
        )}
        <Button
          aria-disabled={bloqueado}
          aria-describedby={falta ? 'toma-falta' : undefined}
          onClick={() => !bloqueado && onSiguiente()}
          className="px-4 max-sm:flex-1"
        >
          Siguiente
          <IconoSiguiente className="size-4.5" />
        </Button>
      </div>
    </div>
  )
}

function Combo({ cantidad, cotizacion, cotizacionFallo, sinCombo, onSinCombo }: Props) {
  if (cantidad === 0) return null
  if (cotizacionFallo && !cotizacion) return <p className="text-soft">Sin precio: se calcula al guardar.</p>
  if (!cotizacion) return <p className="text-soft">Calculando…</p>
  if (cotizacion.limiteSuperado || cotizacion.combos.length === 0) return <p className="text-soft">Sin combo</p>
  const nombres = nombresCombos(cotizacion)
  if (!sinCombo) {
    return (
      <>
        <p className="dinero min-w-0">
          <span className="flex items-center gap-1 font-semibold text-ok">
            <IconoTilde className="size-4" />
            {nombres} · ahorra {formatPesos(cotizacion.ahorro)}
          </span>
          <span className="text-soft">Por unidad {formatPesos(cotizacion.totalPorUnidad)}</span>
        </p>
        <AccionFila pista="Quitar combo" nombre="Quitar combo" icono={<IconoCerrar className="size-4.5" />} onClick={() => onSinCombo(true)} />
      </>
    )
  }
  return (
    <>
      <p className="dinero min-w-0">
        <span className="block font-semibold">Por unidad, sin combo</span>
        <span className="text-soft">
          Con {nombres}: {formatPesos(cotizacion.total)}
        </span>
      </p>
      <AccionFila
        pista="Volver a aplicar combo"
        nombre="Volver a aplicar combo"
        icono={<IconoReactivar className="size-4.5" />}
        onClick={() => onSinCombo(false)}
      />
    </>
  )
}
