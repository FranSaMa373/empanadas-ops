import { useRef, useState } from 'react'
import type { ReactNode } from 'react'
import { createPortal } from 'react-dom'
import { cn } from '../shared/lib/cn'

type Props = {
  /** Repeats the control's accessible name; hidden from assistive tech. */
  texto: string
  /** Off: the control already shows its label (open sidebar), so no hint. */
  activa?: boolean
  className?: string
  children: ReactNode
}

/**
 * A hint to the right of a sidebar control, shown on hover and keyboard focus. It is portaled to
 * <body> with fixed coordinates so the sidebar's scrolling nav cannot clip it. Esc dismisses it.
 */
export function PistaLateral({ texto, activa = true, className, children }: Props) {
  const ref = useRef<HTMLSpanElement>(null)
  const [pos, setPos] = useState<{ top: number; left: number } | null>(null)

  function mostrar() {
    const caja = ref.current?.getBoundingClientRect()
    if (caja) setPos({ top: caja.top + caja.height / 2, left: caja.right + 8 })
  }
  const ocultar = () => setPos(null)

  if (!activa) return <span className={className}>{children}</span>

  return (
    <span
      ref={ref}
      className={className}
      onMouseEnter={mostrar}
      onMouseLeave={ocultar}
      onFocus={(event) => {
        if (event.target.matches(':focus-visible')) mostrar()
      }}
      onBlur={ocultar}
      onClick={ocultar}
      onKeyDown={(event) => {
        if (event.key === 'Escape') ocultar()
      }}
    >
      {children}
      {pos &&
        createPortal(
          <span
            aria-hidden="true"
            style={{ top: pos.top, left: pos.left }}
            className={cn(
              'pointer-events-none fixed z-50 w-max -translate-y-1/2 rounded-control bg-ink px-2 py-1',
              'text-xs font-semibold text-white shadow-popover motion-safe:animate-aparecer',
            )}
          >
            {texto}
          </span>,
          document.body,
        )}
    </span>
  )
}
