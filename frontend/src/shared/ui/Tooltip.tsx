import { useState } from 'react'
import type { ReactNode } from 'react'
import { cn } from '../lib/cn'

type Props = {
  /** The visible hint; the control inside still needs its own accessible name. */
  texto: string
  /**
   * Which edge of the control the hint lines up with. 'auto': left edge on
   * phones, right edge from 640px (start and end of a table row stay inside).
   * 'fin': always the right edge, for controls at the end of a line.
   */
  alinear?: 'auto' | 'fin'
  /** 'abajo' for controls at the top of the screen (the shell's top bar), where above is cut off. */
  lado?: 'arriba' | 'abajo'
  children: ReactNode
}

/**
 * A short visible hint for an icon-only control, shown on hover and on keyboard
 * focus. It repeats the control's accessible name, so it is hidden from
 * assistive tech. Esc dismisses it; the pointer can move over it (WCAG 1.4.13).
 */
export function Tooltip({ texto, alinear = 'auto', lado = 'arriba', children }: Props) {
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
          // w-max keeps short hints on one line; the max width wraps long ones instead of
          // pushing the page sideways on a phone (an invisible hint still counts for scroll width).
          'absolute z-10 w-max max-w-[min(18rem,calc(100vw-2rem))] rounded-control bg-ink px-2 py-1 text-xs font-semibold text-white shadow-popover',
          lado === 'abajo' ? 'top-full mt-1.5' : 'bottom-full mb-1.5',
          alinear === 'fin' ? 'right-0' : 'left-0 sm:right-0 sm:left-auto',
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
