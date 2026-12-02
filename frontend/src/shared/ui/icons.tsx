import type { ComponentProps } from 'react'
import { cn } from '../lib/cn'

/**
 * Inline icons on a 24px grid, one stroke weight (1.75), round caps and joins, and
 * currentColor, so they follow the text color (direction B: one crisp outline family).
 * They are decorative: the visible label next to them says what the control does, and
 * every icon-only control carries its own accessible name (aria-label, plus a <Tooltip>).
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
    <path d="M3.5 10.5 12 3.5l8.5 7V20a1 1 0 0 1-1 1H15v-6H9v6H4.5a1 1 0 0 1-1-1z" />
  </Icono>
)

/** A storage box: the supplies. */
export const IconoInsumos = (p: P) => (
  <Icono {...p}>
    <rect x="3.5" y="4" width="17" height="4.5" rx="1" />
    <path d="M5 8.5V19a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1V8.5M10 12.5h4" />
  </Icono>
)

/** A shopping cart: the purchases. */
export const IconoCompras = (p: P) => (
  <Icono {...p}>
    <path d="M2.5 3.5h2.8l2.4 11.2a1 1 0 0 0 1 .8h9.2a1 1 0 0 0 1-.8L20.5 7H6" />
    <circle cx="9.5" cy="19.5" r="1.3" />
    <circle cx="17.5" cy="19.5" r="1.3" />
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
    <path d="M9.5 4H5.5a1 1 0 0 0-1 1v14a1 1 0 0 0 1 1h4" />
    <path d="m15 16 4-4-4-4" />
    <path d="M19 12H9.5" />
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
    <path d="M12 17.2h.01" />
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
    <circle cx="12" cy="12" r="8.5" />
    <path d="M12 7.5V12l3 2" />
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
      <path d="M3 16.5h18a9 9 0 0 0-18 0z" />
      <path d="M6.2 12.6l1.2.9M9.4 10.2l.6 1.3M13.9 10.2l-.6 1.3M17.8 12.6l-1.2.9" />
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

/* Direction B additions (artboards 03 and 04). */

/** A magnifier: search ("Ir a…", list search fields). */
export const IconoBuscar = (p: P) => (
  <Icono {...p}>
    <circle cx="11" cy="11" r="6.5" />
    <path d="m20 20-4.2-4.2" />
  </Icono>
)

/** A price tag: Catálogo. */
export const IconoCatalogo = (p: P) => (
  <Icono {...p}>
    <path d="M3.5 12.2V4.5a1 1 0 0 1 1-1h7.7l8.3 8.3a1 1 0 0 1 0 1.4l-7.3 7.3a1 1 0 0 1-1.4 0z" />
    <circle cx="8" cy="8" r="1.5" />
  </Icono>
)

/** A pair of scales on a stand: Finanzas. */
export const IconoFinanzas = (p: P) => (
  <Icono {...p}>
    <path d="M12 3.5v17M7 20.5h10M5 7h14M5 7l-2.5 6a2.5 2.5 0 0 0 5 0zM19 7l-2.5 6a2.5 2.5 0 0 0 5 0z" />
  </Icono>
)

/** A sidebar with an inward chevron: fold the menu (mirror it with -scale-x-100 to unfold). */
export const IconoPlegar = (p: P) => (
  <Icono {...p}>
    <rect x="3.5" y="4" width="17" height="16" rx="2" />
    <path d="M9 4v16M15.5 9.5 13 12l2.5 2.5" />
  </Icono>
)

/** Chevron to the left: previous page, back. */
export const IconoIzquierda = (p: P) => (
  <Icono {...p}>
    <path d="m15 6-6 6 6 6" />
  </Icono>
)

export const IconoImprimir = (p: P) => (
  <Icono {...p}>
    <path d="M7 8.5V3.5h10v5M7 17.5H4.5v-6a2 2 0 0 1 2-2h11a2 2 0 0 1 2 2v6H17" />
    <rect x="7" y="14" width="10" height="6.5" rx="0.5" />
  </Icono>
)

/** Two arrows in a loop: print the comanda again. */
export const IconoReimprimir = (p: P) => (
  <Icono {...p}>
    <path d="M4.5 12a7.5 7.5 0 0 1 13.1-5L19.5 9M19.5 4v5h-5M19.5 12a7.5 7.5 0 0 1-13.1 5L4.5 15M4.5 20v-5h5" />
  </Icono>
)

export const IconoTelefono = (p: P) => (
  <Icono {...p}>
    <path d="M5.5 3.5h3l1.8 4.6-2.2 1.4a11 11 0 0 0 6.4 6.4l1.4-2.2 4.6 1.8v3a2 2 0 0 1-2 2A16 16 0 0 1 3.5 5.5a2 2 0 0 1 2-2z" />
  </Icono>
)

/** A paper bag: pick-up at the shop. */
export const IconoBolsa = (p: P) => (
  <Icono {...p}>
    <path d="M5 8h14l-1 12H6z" />
    <path d="M9 10V7a3 3 0 0 1 6 0v3" />
  </Icono>
)

/** A delivery motorbike: envío. */
export const IconoMoto = (p: P) => (
  <Icono {...p}>
    <circle cx="5.5" cy="16.5" r="2.5" />
    <circle cx="18.5" cy="16.5" r="2.5" />
    <path d="M8 16.5h5l3-6.5h-3M15 6h2.5l1 10.5M8.5 12.5H3.5" />
  </Icono>
)

/** A shop front with an awning: counter sale. */
export const IconoMostrador = (p: P) => (
  <Icono {...p}>
    <path d="M4.5 10.5V20h15v-9.5M3.5 4h17l1 4a2.6 2.6 0 0 1-5 .5 2.6 2.6 0 0 1-5 0 2.6 2.6 0 0 1-5 0A2.6 2.6 0 0 1 2.5 8z" />
    <path d="M10 20v-5h4v5" />
  </Icono>
)

/** A check in a circle: paid. */
export const IconoPagado = (p: P) => (
  <Icono {...p}>
    <circle cx="12" cy="12" r="8.5" />
    <path d="m8.5 12.3 2.4 2.4 4.6-4.9" />
  </Icono>
)

/** A banknote: charge an order. */
export const IconoCobrar = (p: P) => (
  <Icono {...p}>
    <rect x="2.5" y="6" width="19" height="12" rx="2" />
    <circle cx="12" cy="12" r="2.5" />
    <path d="M6 12h.01M18 12h.01" />
  </Icono>
)

/** An x in a circle: cancel an order. */
export const IconoCancelar = (p: P) => (
  <Icono {...p}>
    <circle cx="12" cy="12" r="8.5" />
    <path d="m15 9-6 6M9 9l6 6" />
  </Icono>
)

/** An arrow down onto a line: drop here. */
export const IconoSoltar = (p: P) => (
  <Icono {...p}>
    <path d="M12 4v12M7 11l5 5 5-5M5 20h14" />
  </Icono>
)

/** A down arrow beside lines of decreasing length: sort order. */
export const IconoOrden = (p: P) => (
  <Icono {...p}>
    <path d="M7 4.5v15M4 16.5l3 3 3-3M13.5 6.5h6.5M13.5 12h4.5M13.5 17.5h2.5" />
  </Icono>
)

/** A text cursor in a field: rename. */
export const IconoRenombrar = (p: P) => (
  <Icono {...p}>
    <path d="M12 7.5H4.5A1.5 1.5 0 0 0 3 9v6a1.5 1.5 0 0 0 1.5 1.5H12M19.5 7.5A1.5 1.5 0 0 1 21 9v6a1.5 1.5 0 0 1-1.5 1.5" />
    <path d="M16 4.5v15M13.5 4.5h5M13.5 19.5h5M6.5 12h3" />
  </Icono>
)

/** A power symbol: activate or deactivate. */
export const IconoEncendido = (p: P) => (
  <Icono {...p}>
    <path d="M12 3.5v8" />
    <path d="M6.5 6.8a7.5 7.5 0 1 0 11 0" />
  </Icono>
)

/** A speaker with sound waves: the alert sounds are on. */
export const IconoSonido = (p: P) => (
  <Icono {...p}>
    <path d="M4 9.5h3l4.5-4v13L7 14.5H4a.5.5 0 0 1-.5-.5v-4a.5.5 0 0 1 .5-.5z" />
    <path d="M15 9a4 4 0 0 1 0 6M17.5 6.5a7.5 7.5 0 0 1 0 11" />
  </Icono>
)

/** A speaker crossed out: the alert sounds are muted on this device. */
export const IconoSilencio = (p: P) => (
  <Icono {...p}>
    <path d="M4 9.5h3l4.5-4v13L7 14.5H4a.5.5 0 0 1-.5-.5v-4a.5.5 0 0 1 .5-.5z" />
    <path d="m15.5 9.5 5 5M20.5 9.5l-5 5" />
  </Icono>
)

/** A key: set a new password. */
export const IconoLlave = (p: P) => (
  <Icono {...p}>
    <circle cx="7.5" cy="15.5" r="4" />
    <path d="m10.3 12.7 9.2-9.2M16.5 6.5l2.5 2.5M14 9l2 2" />
  </Icono>
)

/** A person in a circle: the own account. */
export const IconoCuenta = (p: P) => (
  <Icono {...p}>
    <circle cx="12" cy="12" r="9" />
    <circle cx="12" cy="10" r="3" />
    <path d="M6.5 18.2c1.2-2 3.1-3 5.5-3s4.3 1 5.5 3" />
  </Icono>
)
