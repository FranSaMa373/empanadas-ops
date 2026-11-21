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

export const IconoImprimir = (p: P) => (
  <Icono {...p}>
    <path d="M7 9V3h10v6" />
    <rect x="3" y="9" width="18" height="8" rx="1.5" />
    <path d="M7 14h10v7H7z" />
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
