import type { ReactNode } from 'react'
import { cn } from '../lib/cn'

type Props = { tono: 'ok' | 'apagada'; children: ReactNode }

/** Status pill: a dot plus text, never color alone. */
export function Insignia({ tono, children }: Props) {
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1.5 rounded-full px-2 py-0.5 text-xs font-semibold whitespace-nowrap',
        tono === 'ok' ? 'bg-ok-wash text-ok' : 'bg-wash text-soft',
      )}
    >
      <span aria-hidden="true" className={cn('size-1.5 rounded-full', tono === 'ok' ? 'bg-ok' : 'bg-soft')} />
      {children}
    </span>
  )
}
