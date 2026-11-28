import type { ReactNode } from 'react'
import { cn } from '../../../shared/lib/cn'
import type { EstadoPago, MedioPago } from './comandasApi'
import type { TonoColumna } from './tableroVista'

/** Short form for the payment pill: "Pagado · MP". */
const medioCorto: Record<MedioPago, string> = { MERCADO_PAGO: 'MP', EFECTIVO: 'Efectivo' }

const tonos: Record<TonoColumna, { pill: string; punto: string }> = {
  listo: { pill: 'bg-ok-wash text-ok', punto: 'bg-ok' },
  atento: { pill: 'bg-accent-wash text-accent', punto: 'bg-accent' },
  quieto: { pill: 'bg-wash text-ink', punto: 'bg-soft' },
  fuera: { pill: 'bg-wash text-soft line-through decoration-1', punto: 'bg-soft' },
}

/** The dot of a column head or a pill: decorative, the word always goes with it. */
export function Punto({ tono, className }: { tono: TonoColumna; className?: string }) {
  return <span aria-hidden="true" className={cn('size-2 shrink-0 rounded-full', tonos[tono].punto, className)} />
}

/** A compact pill: a dot plus text, never color alone. */
function Pastilla({ tono, children }: { tono: TonoColumna; children: ReactNode }) {
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1.5 rounded-full px-2 py-0.5 text-xs font-semibold whitespace-nowrap',
        tonos[tono].pill,
      )}
    >
      <Punto tono={tono} className="size-1.5" />
      {children}
    </span>
  )
}

/** "Pagado · MP", "Pagado · Efectivo" or "Por cobrar" (L18). */
export function PastillaPago({ pago, medio }: { pago: EstadoPago; medio: MedioPago | null | undefined }) {
  if (pago === 'SIN_PAGAR') return <Pastilla tono="atento">Por cobrar</Pastilla>
  return <Pastilla tono="listo">Pagado{medio ? ` · ${medioCorto[medio]}` : ''}</Pastilla>
}
