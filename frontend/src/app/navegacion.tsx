import type { ReactNode } from 'react'
import {
  IconoBalanza,
  IconoCompras,
  IconoCuenta,
  IconoEngranaje,
  IconoInicio,
  IconoInsumos,
  IconoMoneda,
  IconoProductos,
  IconoReloj,
} from '../shared/ui/icons'

/** The sidebar's groups and the breadcrumb of each screen (used by AppLayout). */

/**
 * `activa`: when the link counts as the current page; by default its path and everything under it
 * ("/pedidos" must light up on its dialog "/pedidos/nuevo").
 */
export type Enlace = {
  to: string
  label: string
  icono: ReactNode
  soloDuenio?: boolean
  activa?: (pathname: string) => boolean
}
export type Grupo = { etiqueta: string; enlaces: Enlace[] }

export const grupos: Grupo[] = [
  { etiqueta: 'General', enlaces: [{ to: '/', label: 'Inicio', icono: <IconoInicio className="size-4.5" /> }] },
  // The counter: taking orders and following them through the night (staff and owner).
  { etiqueta: 'Atención', enlaces: [
    // "Tomar pedido" is a dialog of Pedidos (/pedidos/nuevo), so Pedidos stays lit while it is open.
    {
      to: '/pedidos',
      label: 'Pedidos',
      icono: <IconoReloj className="size-4.5" />,
      activa: (p) => p === '/pedidos' || p.startsWith('/pedidos/nuevo'),
    },
  ] },
  {
    // Everything behind the counter: what an empanada costs and sells for. WhatsApp will get its own group.
    etiqueta: 'Gestión',
    enlaces: [
      { to: '/productos', label: 'Productos', icono: <IconoProductos className="size-4.5" />, soloDuenio: true },
      { to: '/catalogo', label: 'Catálogo', icono: <IconoMoneda className="size-4.5" />, soloDuenio: true },
      { to: '/insumos', label: 'Insumos', icono: <IconoInsumos className="size-4.5" />, soloDuenio: true },
      { to: '/compras', label: 'Compras', icono: <IconoCompras className="size-4.5" />, soloDuenio: true },
      // S14: the money of the shop (cash close and break-even), as sub-tabs of one entry.
      { to: '/finanzas', label: 'Finanzas', icono: <IconoBalanza className="size-4.5" />, soloDuenio: true },
    ],
  },
]

/**
 * The shop's basic settings (S9), owner only: the gear at the end of the profile line in the
 * sidebar's foot (S11), not a text entry; `label` is its aria-label and tooltip.
 */
export const configuracion: Enlace = {
  to: '/configuracion',
  label: 'Configuración',
  icono: <IconoEngranaje className="size-4.5" />,
  soloDuenio: true,
}

/** The own account (S5): every user, from the profile block in the sidebar's foot. */
export const cuenta: Enlace = {
  to: '/cuenta',
  label: 'Mi cuenta',
  icono: <IconoCuenta className="size-4.5" />,
}

/** Breadcrumb of the current screen, from the first URL segment. */
export function migas(pathname: string): string[] {
  if (pathname.startsWith('/pedidos/nuevo')) return ['Atención', 'Pedidos', 'Tomar pedido']
  if (pathname.startsWith('/pedidos')) return ['Atención', 'Pedidos']
  if (pathname.startsWith('/insumos/movimientos')) return ['Gestión', 'Insumos', 'Movimientos']
  if (pathname.startsWith('/insumos')) return ['Gestión', 'Insumos']
  if (pathname.startsWith('/productos/movimientos')) return ['Gestión', 'Productos', 'Movimientos']
  if (pathname.startsWith('/compras')) return ['Gestión', 'Compras']
  if (pathname.startsWith('/catalogo/tarifas')) return ['Gestión', 'Catálogo', 'Tarifas']
  if (pathname.startsWith('/catalogo/combos')) return ['Gestión', 'Catálogo', 'Combos']
  if (pathname.startsWith('/catalogo/cotizar')) return ['Gestión', 'Catálogo', 'Cotizar']
  if (pathname.startsWith('/catalogo')) return ['Gestión', 'Catálogo']
  if (pathname.startsWith('/finanzas/equilibrio')) return ['Gestión', 'Finanzas', 'Equilibrio']
  if (pathname.startsWith('/finanzas')) return ['Gestión', 'Finanzas', 'Cierre de caja']
  if (pathname.startsWith('/configuracion/costos-fijos')) return ['Configuración', 'Costos fijos']
  if (pathname.startsWith('/configuracion/pedidos')) return ['Configuración', 'Pedidos']
  if (pathname.startsWith('/configuracion/usuarios')) return ['Configuración', 'Usuarios']
  if (pathname.startsWith('/configuracion')) return ['Configuración', 'Negocio']
  if (pathname.startsWith('/productos')) return ['Gestión', 'Productos']
  if (pathname.startsWith('/cuenta')) return ['Mi cuenta']
  return ['Inicio']
}
