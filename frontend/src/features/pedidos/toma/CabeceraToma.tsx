import type { ReactNode, Ref } from 'react'
import { cn } from '../../../shared/lib/cn'
import { Button } from '../../../shared/ui/Button'
import { IconoCerrar } from '../../../shared/ui/icons'
import { Tooltip } from '../../../shared/ui/Tooltip'
import { MOSTRADOR, plural, type Retiro } from './tomaPedido'

export type Paso = 1 | 2

const NOMBRE_PASO: Record<Paso, string> = { 1: 'Gustos', 2: 'Retiro y cliente' }

type Props = {
  paso: Paso
  numero: number | undefined
  retiro: Retiro
  horno: number
  fritas: number
  /** The step's heading: focus lands on it when the step changes. */
  tituloRef: Ref<HTMLHeadingElement>
  /** The dialog's close control (the X, icon only), at the top right end of the row. */
  cerrar: ReactNode
}

const rotulo = 'block text-xs font-semibold tracking-wider text-soft uppercase'

/**
 * Head of the comanda (S1, S9, L14, S10 of ajustes-pedidos): the order number, then what this step is
 * about — step 1 the running count ("¿cuántas voy?"), step 2 the pickup time — the step and the X.
 * Tone steps (wash), no heavy boxes.
 */
export function CabeceraToma(props: Props) {
  const { paso, numero, retiro, horno, fritas, tituloRef, cerrar } = props
  const cantidad = horno + fritas
  const falta = retiro === null
  return (
    <div className="flex flex-wrap items-center gap-x-3 gap-y-2 sm:gap-x-4">
      <div className="flex flex-col">
        <span className={rotulo}>Pedido N°</span>
        <strong className="dinero text-2xl leading-tight font-semibold tracking-tight">{numero ?? '—'}</strong>
      </div>
      {paso === 1 ? (
        // What she answers when the customer asks "¿cuántas voy?" (L11, L13 of pedidos-comanda).
        <div role="status" className="flex items-center gap-3 rounded-panel bg-wash px-3 py-1">
          <p className="flex flex-col">
            <span className={rotulo}>Empanadas</span>
            <span className="dinero text-sm text-soft">
              {horno} horno · {plural(fritas, 'frita')}
            </span>
          </p>
          <strong
            className={cn(
              'dinero text-[2rem] leading-none font-bold tracking-tight',
              cantidad === 0 && 'font-semibold text-soft',
            )}
          >
            {cantidad}
          </strong>
        </div>
      ) : (
        <div className={cn('flex items-center gap-3 rounded-panel px-3 py-1', falta ? 'bg-accent-wash' : 'bg-wash')}>
          <span className={rotulo}>Retira</span>
          <strong
            aria-live="polite"
            className={cn(
              'dinero leading-none font-bold tracking-tight',
              falta ? 'text-lg text-accent' : retiro === MOSTRADOR ? 'text-xl' : 'text-[2rem]',
            )}
          >
            {falta ? 'Falta la hora' : retiro === MOSTRADOR ? 'MOSTRADOR' : retiro}
          </strong>
        </div>
      )}
      <h2
        ref={tituloRef}
        tabIndex={-1}
        data-paso-titulo
        className="ml-auto text-sm font-semibold text-soft focus-visible:outline-none max-sm:order-last max-sm:basis-full"
      >
        Paso {paso} de 2 · <span className="text-ink">{NOMBRE_PASO[paso]}</span>
      </h2>
      <div className="max-sm:ml-auto">{cerrar}</div>
    </div>
  )
}

/**
 * The dialog's only close control (S11): the universal X alone with its tooltip and aria-label. It
 * asks first if something is written; Esc does the same.
 */
export function BotonCerrar({ onCerrar }: { onCerrar: () => void }) {
  return (
    <Tooltip texto="Cerrar" alinear="fin">
      <Button variant="ghost" icono aria-label="Cerrar" onClick={onCerrar} className="text-soft hover:text-ink">
        <IconoCerrar className="size-5" />
      </Button>
    </Tooltip>
  )
}
