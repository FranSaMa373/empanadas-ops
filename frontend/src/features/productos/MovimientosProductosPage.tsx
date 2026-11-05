import { SubPestanias, type Pestania } from '../../shared/ui/SubPestanias'
import { MovimientosStock } from '../stock/MovimientosStock'
import { useProductos } from './queries'

const PESTANIAS: readonly Pestania[] = [
  // The list's dialogs (/productos/nuevo, /productos/:id…) still belong to the "Productos" tab.
  { to: '/productos', etiqueta: 'Productos', activa: (pathname) => !pathname.startsWith('/productos/movimientos') },
  { to: '/productos/movimientos', etiqueta: 'Movimientos' },
]

/** The most the products API returns in one page: enough for the "Producto" filter of a shop's menu. */
const PRODUCTOS_FILTRO = 100

/** "Productos | Movimientos": the two screens of the Productos section. */
export function PestaniasProductos() {
  return <SubPestanias etiqueta="Secciones de Productos" pestanias={PESTANIAS} />
}

/** Route /productos/movimientos: the empanadas' stock ledger. */
export function MovimientosProductosPage() {
  // Every status, by name: an inactive product keeps its movements.
  const productos = useProductos({ estado: 'TODOS', orden: 'nombre,asc' }, 0, PRODUCTOS_FILTRO)
  const items = (productos.data?.contenido ?? []).map((producto) => ({ id: producto.id, nombre: producto.nombre }))

  return (
    <MovimientosStock
      tipo="PRODUCTO"
      titulo="Productos"
      descripcion="Cada ingreso, egreso y ajuste de stock de empanadas, del más nuevo al más viejo."
      pestanias={<PestaniasProductos />}
      items={items}
      nombreItem="producto"
    />
  )
}
