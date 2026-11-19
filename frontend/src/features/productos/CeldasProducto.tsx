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
