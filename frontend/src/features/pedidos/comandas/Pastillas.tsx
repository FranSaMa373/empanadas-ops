import { cn } from '../../../shared/lib/cn'
import { IconoPagado, IconoReloj } from '../../../shared/ui/icons'
import type { EstadoPago, MedioPago } from './comandasApi'
import type { ColumnaTablero } from './tableroVista'

/** Short form of the payment: "Pagado · MP". */
const medioCorto: Record<MedioPago, string> = { MERCADO_PAGO: 'MP', EFECTIVO: 'Efectivo' }

/**
 * The dot of a column head (artboard 03): hollow for Pendiente, brick for En preparación, green for
 * Para retirar, a soft ringed dot for Entregado and Cancelado. Decorative: the name always goes with it.
 */
const puntos: Record<ColumnaTablero, string> = {
  TOMADO: 'border-2 border-line-strong',
  EN_PREPARACION: 'bg-accent',
  PARA_RETIRAR: 'bg-ok',
  RETIRADO: 'bg-soft shadow-[inset_0_0_0_2px_var(--color-panel),0_0_0_1px_var(--color-soft)]',
  CANCELADO: 'bg-soft shadow-[inset_0_0_0_2px_var(--color-panel),0_0_0_1px_var(--color-soft)]',
}

export function Punto({ columna, className }: { columna: ColumnaTablero; className?: string }) {
  return <span aria-hidden="true" className={cn('size-2.5 shrink-0 rounded-full', puntos[columna], className)} />
}

/** "Pagado · MP" (check, green) or "Por cobrar" (clock, brick): an icon plus words, never color alone. */
export function PastillaPago({ pago, medio }: { pago: EstadoPago; medio: MedioPago | null | undefined }) {
  if (pago === 'SIN_PAGAR') {
    return (
      <span className="inline-flex items-center gap-1 text-xs font-semibold whitespace-nowrap text-accent">
        <IconoReloj className="size-4" />
        Por cobrar
      </span>
    )
  }
  return (
    <span className="inline-flex items-center gap-1 text-xs font-semibold whitespace-nowrap text-ok">
      <IconoPagado className="size-4" />
      Pagado{medio ? ` · ${medioCorto[medio]}` : ''}
    </span>
  )
}
