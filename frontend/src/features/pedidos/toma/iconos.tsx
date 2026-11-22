import type { ComponentProps } from 'react'
import { cn } from '../../../shared/lib/cn'

type P = ComponentProps<'svg'>

/** Same drawing rules as shared/ui/icons (currentColor, decorative); only the ones this screen needs. */
function Icono({ className, children, strokeWidth = 1.75, ...props }: P) {
  return (
    <svg
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={strokeWidth}
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      focusable="false"
      className={cn('shrink-0', className ?? 'size-5.5')}
      {...props}
    >
      {children}
    </svg>
  )
}

export const IconoSumar = (p: P) => (
  <Icono strokeWidth={2.25} {...p}>
    <path d="M12 5v14M5 12h14" />
  </Icono>
)

export const IconoRestar = (p: P) => (
  <Icono strokeWidth={2.25} {...p}>
    <path d="M5 12h14" />
  </Icono>
)

/** Same drawing as shared/ui/icons IconoImprimir, so the dialog and the board print with one printer. */
export const IconoImprimir = (p: P) => (
  <Icono {...p}>
    <path d="M7 8.5V3.5h10v5M7 17.5H4.5v-6a2 2 0 0 1 2-2h11a2 2 0 0 1 2 2v6H17" />
    <rect x="7" y="14" width="10" height="6.5" rx="0.5" />
  </Icono>
)

export const IconoTilde = (p: P) => (
  <Icono strokeWidth={2} {...p}>
    <path d="m5 12.5 4.5 4.5L19 7" />
  </Icono>
)

/** Arrow to the right: "Siguiente" (the word stays, it is not a universal symbol on its own). */
export const IconoSiguiente = (p: P) => (
  <Icono strokeWidth={2} {...p}>
    <path d="M5 12h14M13 6l6 6-6 6" />
  </Icono>
)

/** Arrow to the left: "Volver". */
export const IconoVolver = (p: P) => (
  <Icono strokeWidth={2} {...p}>
    <path d="M19 12H5M11 6l-6 6 6 6" />
  </Icono>
)
