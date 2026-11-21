import type { ReactNode } from 'react'
import {
  IconoCalendario,
  IconoCheck,
  IconoCompras,
  IconoInicio,
  IconoInsumos,
  IconoMoneda,
  IconoProductos,
  IconoReloj,
} from '../shared/ui/icons'
import { IconoImprimir } from '../features/pedidos/toma/iconos'

/** The sidebar's groups and the breadcrumb of each screen (used by AppLayout). */

/** `exacto`: active only on that exact path ("/pedidos" must not light up on "/pedidos/nuevo"). */
export type Enlace = { to: string; label: string; icono: ReactNode; soloDuenio?: boolean; exacto?: boolean }
export type Grupo = { etiqueta: string; enlaces: Enlace[] }

export const grupos: Grupo[] = [
  { etiqueta: 'General', enlaces: [{ to: '/', label: 'Inicio', icono: <IconoInicio className="size-4.5" /> }] },
  // The counter: taking orders and following them through the night (staff and owner).
  { etiqueta: 'Atención', enlaces: [
    { to: '/pedidos/nuevo', label: 'Tomar pedido', icono: <IconoImprimir className="size-4.5" /> },
    { to: '/pedidos', label: 'Comandas', icono: <IconoReloj className="size-4.5" />, exacto: true },
    { to: '/pedidos/cierre', label: 'Cierre de caja', icono: <IconoCheck className="size-4.5" />, soloDuenio: true },
  ] },
  {
    // Everything behind the counter: what an empanada costs and sells for. WhatsApp will get its own group.
    etiqueta: 'Gestión',
    enlaces: [
      { to: '/productos', label: 'Productos', icono: <IconoProductos className="size-4.5" />, soloDuenio: true },
      { to: '/catalogo', label: 'Catálogo', icono: <IconoMoneda className="size-4.5" />, soloDuenio: true },
      { to: '/costos-fijos', label: 'Costos fijos', icono: <IconoCalendario className="size-4.5" />, soloDuenio: true },
      { to: '/insumos', label: 'Insumos', icono: <IconoInsumos className="size-4.5" />, soloDuenio: true },
      { to: '/compras', label: 'Compras', icono: <IconoCompras className="size-4.5" />, soloDuenio: true },
    ],
  },
]

/** Breadcrumb of the current screen, from the first URL segment. */
export function migas(pathname: string): string[] {
  if (pathname.startsWith('/pedidos/nuevo')) return ['Atención', 'Tomar pedido']
  if (pathname.startsWith('/pedidos/cierre')) return ['Atención', 'Cierre de caja']
  if (pathname.startsWith('/pedidos')) return ['Atención', 'Comandas']
  if (pathname.startsWith('/insumos/movimientos')) return ['Gestión', 'Insumos', 'Movimientos']
  if (pathname.startsWith('/insumos')) return ['Gestión', 'Insumos']
  if (pathname.startsWith('/productos/movimientos')) return ['Gestión', 'Productos', 'Movimientos']
  if (pathname.startsWith('/compras')) return ['Gestión', 'Compras']
  if (pathname.startsWith('/catalogo/tarifas')) return ['Gestión', 'Catálogo', 'Tarifas']
  if (pathname.startsWith('/catalogo/combos')) return ['Gestión', 'Catálogo', 'Combos']
  if (pathname.startsWith('/catalogo/cotizar')) return ['Gestión', 'Catálogo', 'Cotizar']
  if (pathname.startsWith('/catalogo')) return ['Gestión', 'Catálogo']
  if (pathname.startsWith('/costos-fijos/equilibrio')) return ['Gestión', 'Costos fijos', 'Equilibrio']
  if (pathname.startsWith('/costos-fijos')) return ['Gestión', 'Costos fijos']
  if (pathname.startsWith('/productos')) return ['Gestión', 'Productos']
  return ['Inicio']
}
