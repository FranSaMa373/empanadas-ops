import type { ReactNode, Ref } from 'react'
import { cn } from '../../../shared/lib/cn'
import { MOSTRADOR, plural, type Retiro } from './tomaPedido'

type Props = {
  numero: number | undefined
  retiro: Retiro
  horno: number
  fritas: number
  nombre: string
  telefono: string
  denso: boolean
  nombreRef: Ref<HTMLInputElement>
  onNombre: (nombre: string) => void
  onTelefono: (telefono: string) => void
  /** The dialog's close control, at the right end of the row. */
  cerrar: ReactNode
}

const rotulo = 'text-[16px] font-semibold text-soft'
const campo =
  'w-full rounded-control border border-line-strong bg-panel px-3 text-[20px] text-ink placeholder:text-soft hover:border-soft focus-visible:border-accent'

/** Head of the comanda (S1, S9): number, Retira, the running count, optional name and phone. */
export function CabeceraToma(props: Props) {
  const { numero, retiro, horno, fritas, nombre, telefono, denso, nombreRef, onNombre, onTelefono, cerrar } = props
  const cantidad = horno + fritas
  const falta = retiro === null
  return (
    <div className="flex items-end gap-4">
      <div className="flex min-w-22 flex-col">
        <span className={rotulo}>Pedido N°</span>
        <strong className="dinero text-[34px] leading-[1.1] font-bold">{numero ?? '—'}</strong>
      </div>
      <div
        className={cn(
          'min-w-59 rounded-panel border-2 px-3.5 pt-0.5 pb-1',
          falta ? 'border-dashed border-accent' : 'border-ink',
        )}
      >
        <span className={rotulo}>Retira</span>
        <strong
          aria-live="polite"
          className={cn(
            'dinero block leading-[1.05] font-extrabold tracking-tight',
            falta
              ? 'py-2 text-[22px] text-accent'
              : retiro === MOSTRADOR
                ? 'text-[36px] leading-[1.35]'
                : denso
                  ? 'text-[42px]'
                  : 'text-[48px]',
          )}
        >
          {falta ? 'Falta la hora' : retiro === MOSTRADOR ? 'MOSTRADOR' : retiro}
        </strong>
      </div>
      {/* What she answers when the customer asks "¿cuántas voy?" (L11, L13). */}
      <div role="status" className="min-w-67 rounded-panel border-2 border-wash bg-wash px-3.5 pt-0.5 pb-1">
        <p
          className={cn(
            'dinero flex items-baseline gap-2 text-[22px] leading-[1.05] font-bold',
            cantidad === 0 && 'text-soft',
          )}
        >
          Cantidad empanadas:{' '}
          <strong
            className={cn('tracking-tight', denso ? 'text-[42px]' : 'text-[48px]', cantidad ? 'font-extrabold' : 'font-semibold')}
          >
            {cantidad}
          </strong>
        </p>
        <p className="dinero text-[15px] text-soft">
          {horno} al horno · {plural(fritas, 'frita')}
        </p>
      </div>
      <div className="flex-1">
        <label htmlFor="toma-nombre" className="mb-0.5 block text-[16px] font-semibold">
          Nombre <span className="font-normal text-soft">(opcional)</span>
        </label>
        <input
          ref={nombreRef}
          id="toma-nombre"
          autoComplete="off"
          maxLength={60}
          placeholder="Ej.: María"
          className={cn(campo, denso ? 'min-h-12' : 'min-h-14')}
          value={nombre}
          onChange={(e) => onNombre(e.target.value)}
        />
      </div>
      <div className="flex-1">
        <label htmlFor="toma-telefono" className="mb-0.5 block text-[16px] font-semibold">
          Teléfono <span className="font-normal text-soft">(opcional)</span>
        </label>
        <input
          id="toma-telefono"
          inputMode="tel"
          autoComplete="off"
          maxLength={30}
          placeholder="Ej.: 351 555-1234"
          className={cn(campo, denso ? 'min-h-12' : 'min-h-14')}
          value={telefono}
          onChange={(e) => onTelefono(e.target.value)}
        />
      </div>
      {cerrar}
    </div>
  )
}
