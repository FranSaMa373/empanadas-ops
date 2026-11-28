import type { ComponentProps } from 'react'
import { cn } from '../lib/cn'

/**
 * Inline icons, one stroke weight (1.75) and currentColor, so they follow the
 * text color. They are decorative: the visible label next to them says what
 * the control does. The few icon-only controls (Cerrar, Ver detalles) carry
 * their own accessible name.
 */
function Icono({ className, children, ...props }: ComponentProps<'svg'>) {
  return (
    <svg
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={1.75}
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      focusable="false"
      // Default size only when the caller gives none: cn() does not merge classes, and with both
      // present the CSS order decides (size-6 used to win over every size-4.5 / size-4).
      className={cn(!className?.includes('size-') && 'size-6', 'shrink-0', className)}
      {...props}
    >
      {children}
    </svg>
  )
}

type P = ComponentProps<'svg'>

export const IconoInicio = (p: P) => (
  <Icono {...p}>
    <path d="M3 11.5 12 4l9 7.5" />
    <path d="M5.5 10v9.5h13V10" />
    <path d="M10 19.5v-5h4v5" />
  </Icono>
)

export const IconoInsumos = (p: P) => (
  <Icono {...p}>
    <path d="M12 3 3.5 7.5v9L12 21l8.5-4.5v-9L12 3Z" />
    <path d="M3.5 7.5 12 12l8.5-4.5" />
    <path d="M12 12v9" />
  </Icono>
)

export const IconoCompras = (p: P) => (
  <Icono {...p}>
    <path d="M6 3h12v18l-3-2-3 2-3-2-3 2V3Z" />
    <path d="M9 8h6" />
    <path d="M9 12h6" />
  </Icono>
)

export const IconoMenu = (p: P) => (
  <Icono {...p}>
    <path d="M4 7h16M4 12h16M4 17h16" />
  </Icono>
)

export const IconoCerrar = (p: P) => (
  <Icono {...p}>
    <path d="m6 6 12 12M18 6 6 18" />
  </Icono>
)

export const IconoSalir = (p: P) => (
  <Icono {...p}>
    <path d="M10 4H5v16h5" />
    <path d="m15 8 4 4-4 4" />
    <path d="M19 12H9" />
  </Icono>
)

export const IconoMas = (p: P) => (
  <Icono {...p}>
    <path d="M12 5v14M5 12h14" />
  </Icono>
)

export const IconoEditar = (p: P) => (
  <Icono {...p}>
    <path d="m4 20 1-4L16.5 4.5a2.1 2.1 0 0 1 3 3L8 19l-4 1Z" />
    <path d="m14.5 6.5 3 3" />
  </Icono>
)

export const IconoAnular = (p: P) => (
  <Icono {...p}>
    <circle cx="12" cy="12" r="9" />
    <path d="m5.6 5.6 12.8 12.8" />
  </Icono>
)

export const IconoQuitar = (p: P) => (
  <Icono {...p}>
    <path d="M4 7h16" />
    <path d="M9 7V4h6v3" />
    <path d="m6 7 1 13h10l1-13" />
  </Icono>
)

export const IconoFlecha = (p: P) => (
  <Icono {...p}>
    <path d="m9 6 6 6-6 6" />
  </Icono>
)

export const IconoAbajo = (p: P) => (
  <Icono {...p}>
    <path d="m6 9 6 6 6-6" />
  </Icono>
)

export const IconoAlerta = (p: P) => (
  <Icono {...p}>
    <path d="M12 3.5 2.5 20h19L12 3.5Z" />
    <path d="M12 10v4.5" />
    <path d="M12 17.5h.01" />
  </Icono>
)

export const IconoReintentar = (p: P) => (
  <Icono {...p}>
    <path d="M20 12a8 8 0 1 1-2.3-5.7" />
    <path d="M20 4v5h-5" />
  </Icono>
)

/** Undo arrow: bring something back (reactivate a supply). */
export const IconoReactivar = (p: P) => (
  <Icono {...p}>
    <path d="M9 14 4 9l5-5" />
    <path d="M4 9h10.5a5.5 5.5 0 0 1 0 11H11" />
  </Icono>
)

export const IconoCheck = (p: P) => (
  <Icono {...p}>
    <path d="m5 12.5 4.5 4.5L19 7" />
  </Icono>
)

export const IconoFiltros = (p: P) => (
  <Icono {...p}>
    <path d="M4 5h16l-6.2 7.4V19l-3.6-1.8v-4.8L4 5Z" />
  </Icono>
)

export const IconoSube = (p: P) => (
  <Icono {...p}>
    <path d="M12 19V5" />
    <path d="m6 11 6-6 6 6" />
  </Icono>
)

export const IconoBaja = (p: P) => (
  <Icono {...p}>
    <path d="M12 5v14" />
    <path d="m6 13 6 6 6-6" />
  </Icono>
)

/** Up and down chevrons: a column that can sort the list but does not right now. */
export const IconoOrdenable = (p: P) => (
  <Icono {...p}>
    <path d="m8 9.5 4-4 4 4" />
    <path d="m8 14.5 4 4 4-4" />
  </Icono>
)

export const IconoCalendario = (p: P) => (
  <Icono {...p}>
    <rect x="3.5" y="5" width="17" height="15.5" rx="2" />
    <path d="M3.5 10h17M8 3v4M16 3v4" />
  </Icono>
)

export const IconoPersonas = (p: P) => (
  <Icono {...p}>
    <circle cx="9" cy="8.5" r="3.5" />
    <path d="M2.5 20c.6-3.6 3.2-5.5 6.5-5.5s5.9 1.9 6.5 5.5" />
    <path d="M16 5.3a3.5 3.5 0 0 1 0 6.4M18 14.8c1.9.7 3.1 2.4 3.5 5.2" />
  </Icono>
)

export const IconoReloj = (p: P) => (
  <Icono {...p}>
    <circle cx="12" cy="12" r="9" />
    <path d="M12 7v5l3.5 2" />
  </Icono>
)

export const IconoMoneda = (p: P) => (
  <Icono {...p}>
    <circle cx="12" cy="12" r="9" />
    <path d="M14.8 9.2c-.5-.9-1.5-1.4-2.8-1.4-1.6 0-2.8.8-2.8 2s1 1.7 2.8 2.2 2.8.9 2.8 2.2-1.2 2-2.8 2c-1.3 0-2.4-.5-2.9-1.5" />
    <path d="M12 6v1.8M12 16.2V18" />
  </Icono>
)

export const IconoOjo = (p: P) => (
  <Icono {...p}>
    <path d="M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12Z" />
    <circle cx="12" cy="12" r="3" />
  </Icono>
)

/** A half-moon pastry with its crimped edge: the products (empanadas). */
export function IconoProductos(props: P) {
  return (
    <Icono {...props}>
      <path d="M3 15a9 9 0 0 1 18 0z" />
      <path d="M6 15v1.5M9 15v1.5M12 15v1.5M15 15v1.5M18 15v1.5" />
    </Icono>
  )
}

/** An arrow into a tray: stock comes in (empanadas made). */
export const IconoIngresar = (p: P) => (
  <Icono {...p}>
    <path d="M12 3v11" />
    <path d="m7.5 9.5 4.5 4.5 4.5-4.5" />
    <path d="M4 14v6h16v-6" />
  </Icono>
)

/** An arrow out of a tray: stock goes out ("gasté X"). */
export const IconoEgresar = (p: P) => (
  <Icono {...p}>
    <path d="M12 14V3" />
    <path d="m7.5 7.5 4.5-4.5 4.5 4.5" />
    <path d="M4 14v6h16v-6" />
  </Icono>
)

/** A gear: Configuración. */
export const IconoEngranaje = (p: P) => (
  <Icono {...p}>
    <circle cx="12" cy="12" r="3" />
    <path d="M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1Z" />
  </Icono>
)

/** A balance: Equilibrio (what to sell to cover the fixed costs). */
export const IconoBalanza = (p: P) => (
  <Icono {...p}>
    <path d="M12 4v16M8 20h8M5 7h14" />
    <path d="m5 7-3 6.5a3.2 3.2 0 0 0 6 0ZM19 7l-3 6.5a3.2 3.2 0 0 0 6 0Z" />
  </Icono>
)
