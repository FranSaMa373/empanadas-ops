import type { ReactNode } from 'react'
import { cn } from '../../../shared/lib/cn'
import type { EstadoPago, EstadoPedido, MedioPago } from './comandasApi'
import { etiquetaEstado } from './comandasVista'

/** Short form for the payment pill: "Pagado · MP". */
const medioCorto: Record<MedioPago, string> = { MERCADO_PAGO: 'MP', EFECTIVO: 'Efectivo' }

type Tono = 'listo' | 'atento' | 'quieto' | 'fuera'

const tonos: Record<Tono, { pill: string; punto: string }> = {
  listo: { pill: 'bg-ok-wash text-ok', punto: 'bg-ok' },
  atento: { pill: 'bg-accent-wash text-accent', punto: 'bg-accent' },
  quieto: { pill: 'bg-wash text-ink', punto: 'bg-soft' },
  fuera: { pill: 'bg-wash text-soft line-through decoration-1', punto: 'bg-soft' },
}

const tonoEstado: Record<EstadoPedido, Tono> = {
  TOMADO: 'quieto',
  EN_PREPARACION: 'atento',
  EN_CAMINO: 'atento',
  PARA_RETIRAR: 'listo',
  RETIRADO: 'quieto',
  CANCELADO: 'fuera',
}

/** A larger status pill than Insignia, readable from a step back: a dot plus text, never color alone. */
function Pastilla({ tono, children }: { tono: Tono; children: ReactNode }) {
  return (
    <span
      className={cn(
        'inline-flex items-center gap-2 rounded-full px-3 py-1 text-base font-semibold whitespace-nowrap',
        tonos[tono].pill,
      )}
    >
      <span aria-hidden="true" className={cn('size-2 rounded-full', tonos[tono].punto)} />
      {children}
    </span>
  )
}

export function PastillaEstado({ estado }: { estado: EstadoPedido }) {
  return <Pastilla tono={tonoEstado[estado]}>{etiquetaEstado[estado]}</Pastilla>
}

export function PastillaPago({ pago, medio }: { pago: EstadoPago; medio: MedioPago | null | undefined }) {
  if (pago === 'SIN_PAGAR') return <Pastilla tono="atento">Sin pagar</Pastilla>
  return <Pastilla tono="listo">Pagado{medio ? ` · ${medioCorto[medio]}` : ''}</Pastilla>
}
