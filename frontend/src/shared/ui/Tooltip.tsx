import { useState } from 'react'
import type { ReactNode } from 'react'
import { cn } from '../lib/cn'

type Props = {
  /** The visible hint; the control inside still needs its own accessible name. */
  texto: string
  children: ReactNode
}

/**
 * A short visible hint for an icon-only control, shown on hover and on keyboard
 * focus. It repeats the control's accessible name, so it is hidden from
 * assistive tech. Esc dismisses it; the pointer can move over it (WCAG 1.4.13).
 * Anchored to the left edge on phones and to the right edge from 640px, so it
 * stays inside the table at the start and the end of a row.
 */
export function Tooltip({ texto, children }: Props) {
  const [oculto, setOculto] = useState(false)

  return (
    <span
      className="group relative inline-flex"
      onKeyDown={(event) => {
        if (event.key === 'Escape') setOculto(true)
      }}
      onMouseLeave={() => setOculto(false)}
      onBlur={() => setOculto(false)}
    >
      {children}
      <span
        aria-hidden="true"
        className={cn(
          'absolute bottom-full left-0 z-10 mb-2 rounded-control bg-ink px-2.5 py-1 text-xs font-semibold whitespace-nowrap text-white sm:right-0 sm:left-auto',
          'invisible opacity-0 transition-opacity duration-150',
          'group-hover:visible group-hover:opacity-100 group-has-focus-visible:visible group-has-focus-visible:opacity-100',
          oculto && 'hidden',
        )}
      >
        {texto}
      </span>
    </span>
  )
}
