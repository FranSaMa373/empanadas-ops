import type { ReactNode } from 'react'
import { cn } from '../lib/cn'

type Tono = 'ok' | 'apagada' | 'aviso'

type Props = { tono: Tono; children: ReactNode }

const tonos: Record<Tono, { pill: string; punto: string }> = {
  ok: { pill: 'bg-ok-wash text-ok', punto: 'bg-ok' },
  // Off: a hollow dot, so the state does not rely on the hue.
  apagada: { pill: 'bg-wash text-soft', punto: 'shadow-[inset_0_0_0_1.5px_currentColor]' },
  // Something is missing (a cost that cannot be computed yet): Brick on Accent Wash, 5.9:1.
  aviso: { pill: 'bg-accent-wash text-accent', punto: 'bg-accent' },
}

/** Status pill: a dot plus text, never color alone. */
export function Insignia({ tono, children }: Props) {
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1.5 rounded-full px-2 py-0.5 text-xs font-semibold whitespace-nowrap',
        tonos[tono].pill,
      )}
    >
      <span aria-hidden="true" className={cn('size-1.5 shrink-0 rounded-full', tonos[tono].punto)} />
      {children}
    </span>
  )
}
