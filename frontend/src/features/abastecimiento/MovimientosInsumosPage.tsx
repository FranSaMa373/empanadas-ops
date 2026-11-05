import { SubPestanias, type Pestania } from '../../shared/ui/SubPestanias'
import { MovimientosStock } from '../stock/MovimientosStock'
import { useInsumos } from './queries'

const PESTANIAS: readonly Pestania[] = [
  // The list's dialogs (/insumos/nuevo, /insumos/:id/editar…) still belong to the "Insumos" tab.
  { to: '/insumos', etiqueta: 'Insumos', activa: (pathname) => !pathname.startsWith('/insumos/movimientos') },
  { to: '/insumos/movimientos', etiqueta: 'Movimientos' },
]

/** "Insumos | Movimientos": the two screens of the Insumos section. */
export function PestaniasInsumos() {
  return <SubPestanias etiqueta="Secciones de Insumos" pestanias={PESTANIAS} />
}

/** Route /insumos/movimientos: the supplies' stock ledger. */
export function MovimientosInsumosPage() {
  // Every status: an inactive supply keeps its movements.
  const insumos = useInsumos('TODOS')
  const items = (insumos.data ?? []).map((insumo) => ({ id: insumo.id, nombre: insumo.nombre }))

  return (
    <MovimientosStock
      tipo="INSUMO"
      titulo="Insumos"
      descripcion="Cada ingreso, egreso y ajuste de stock, del más nuevo al más viejo."
      pestanias={<PestaniasInsumos />}
      items={items}
      nombreItem="insumo"
    />
  )
}
