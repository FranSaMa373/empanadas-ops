import { Insignia } from '../../shared/ui/Insignia'
import { formatStock } from '../stock/stockVista'
import type { Acciones } from './AccionesProducto'
import type { ProductoResumen } from './productosApi'

/** Pieces shared by the desktop table (TablaProductos) and the phone list (ListaProductosMovil). */

export function Inactivo() {
  return <Insignia tono="apagada">Inactivo</Insignia>
}

/** Empanadas in units; a dash while the balances load or if they failed (the Alert says why). */
export function StockProducto({ producto, acciones }: { producto: ProductoResumen; acciones: Acciones }) {
  const cantidad = acciones.stockDe(producto)
  return cantidad === undefined ? '—' : formatStock(cantidad, null)
}

/** The comanda's short name as a small tag ("JyQ"); without one the comanda prints the full name. */
export function NombreCorto({ nombreCorto }: { nombreCorto?: string }) {
  if (!nombreCorto) {
    return (
      <span className="text-soft">
        <span aria-hidden="true">—</span>
        <span className="sr-only">Sin nombre corto</span>
      </span>
    )
  }
  return (
    <span className="rounded-sm border border-line bg-page px-1.5 py-0.5 text-xs font-semibold tracking-wider whitespace-nowrap text-soft">
      {nombreCorto}
    </span>
  )
}

/** Activo / Inactivo as a pill with a dot (never color alone). */
export function EstadoProducto({ activo }: { activo: boolean }) {
  return activo ? <Insignia tono="ok">Activo</Insignia> : <Inactivo />
}
