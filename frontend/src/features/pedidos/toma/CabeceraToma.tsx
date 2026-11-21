import type { ReactNode, Ref } from 'react'
import { cn } from '../../../shared/lib/cn'
import { IconoCerrar } from '../../../shared/ui/icons'
import { MOSTRADOR, plural, type Retiro } from './tomaPedido'

export type Paso = 1 | 2

const NOMBRE_PASO: Record<Paso, string> = { 1: 'Gustos', 2: 'Retiro y cliente' }

type Props = {
  paso: Paso
  numero: number | undefined
  retiro: Retiro
  horno: number
  fritas: number
  denso: boolean
  /** The step's heading: focus lands on it when the step changes. */
  tituloRef: Ref<HTMLHeadingElement>
  /** The dialog's close control (the X, icon only), at the top right end of the row. */
  cerrar: ReactNode
}

const rotulo = 'text-[16px] font-semibold text-soft'

/**
 * Head of the comanda (S1, S9, L14): the order number, then what this step is about — step 1 the
 * running count ("¿cuántas voy?"), step 2 the big Retira box — the step indicator and the X.
 */
export function CabeceraToma(props: Props) {
  const { paso, numero, retiro, horno, fritas, denso, tituloRef, cerrar } = props
  const cantidad = horno + fritas
  const falta = retiro === null
  return (
    <div className="flex items-start gap-4">
      <div className="flex min-w-22 flex-col self-end">
        <span className={rotulo}>Pedido N°</span>
        <strong className="dinero text-[34px] leading-[1.1] font-bold">{numero ?? '—'}</strong>
      </div>
      {paso === 1 ? (
        // What she answers when the customer asks "¿cuántas voy?" (L11, L13 of pedidos-comanda).
        <div role="status" className="min-w-67 self-end rounded-panel border-2 border-wash bg-wash px-3.5 pt-0.5 pb-1">
          <p
            className={cn(
              'dinero flex items-baseline gap-2 text-[22px] leading-[1.05] font-bold',
              cantidad === 0 && 'text-soft',
            )}
          >
            Cantidad empanadas:{' '}
            <strong
              className={cn(
                'tracking-tight',
                denso ? 'text-[42px]' : 'text-[48px]',
                cantidad ? 'font-extrabold' : 'font-semibold',
              )}
            >
              {cantidad}
            </strong>
          </p>
          <p className="dinero text-[15px] text-soft">
            {horno} al horno · {plural(fritas, 'frita')}
          </p>
        </div>
      ) : (
        <div
          className={cn(
            'min-w-59 self-end rounded-panel border-2 px-3.5 pt-0.5 pb-1',
            falta ? 'border-dashed border-accent' : 'border-ink',
          )}
        >
          <span className={rotulo}>Retira</span>
          <strong
            aria-live="polite"
            className={cn(
              'dinero block leading-[1.05] font-extrabold tracking-tight',
              falta ? 'py-2 text-[22px] text-accent' : retiro === MOSTRADOR ? 'text-[36px] leading-[1.35]' : 'text-[48px]',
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
        className="ml-auto self-center rounded-full bg-wash px-3.5 py-1 text-[16px] font-semibold text-soft focus-visible:outline-none"
      >
        Paso {paso} de 2 · <span className="text-ink">{NOMBRE_PASO[paso]}</span>
      </h2>
      {cerrar}
    </div>
  )
}

/**
 * The dialog's only close control (S11): the universal X alone, no visible label (aria-label and the
 * native tooltip). It asks first if something is written; Esc does the same.
 */
export function BotonCerrar({ onCerrar }: { onCerrar: () => void }) {
  return (
    <button
      type="button"
      onClick={onCerrar}
      aria-label="Cerrar"
      title="Cerrar"
      className="grid size-12 flex-none place-items-center self-start rounded-control text-soft transition-colors duration-150 hover:bg-wash hover:text-ink"
    >
      <IconoCerrar className="size-6" />
    </button>
  )
}
