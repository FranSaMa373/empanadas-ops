import type { Orden } from '../../shared/lib/orden'
import { Field } from '../../shared/ui/Field'
import { OrdenarPor, PanelFiltros } from '../../shared/ui/Filtros'
import { COLUMNAS_ORDEN_COMPRAS, type CampoOrdenCompras } from './comprasVista'

type Props = {
  /** The panel's id (the "Filtros" button controls it); the fields' ids derive from it. */
  id: string
  desde: string
  hasta: string
  /** Writes one filter to the URL (and goes back to the first page). */
  fijarFiltro: (clave: string, valor: string) => void
  orden: Orden<CampoOrdenCompras>
  onCambiarOrden: (orden: Orden<CampoOrdenCompras>) => void
}

/** The "Filtros" panel of Compras: the dates and the order (search and status are in the toolbar) (for phones, where there are no headers). */
export function FiltrosComprasPanel({ id, desde, hasta, fijarFiltro, orden, onCambiarOrden }: Props) {
  return (
    <PanelFiltros id={id}>
      <Field
        label="Desde"
        type="date"
        value={desde}
        max={hasta || undefined}
        onChange={(e) => fijarFiltro('desde', e.target.value)}
      />
      <Field
        label="Hasta"
        type="date"
        value={hasta}
        min={desde || undefined}
        onChange={(e) => fijarFiltro('hasta', e.target.value)}
      />
      <OrdenarPor id={`${id}-orden`} columnas={COLUMNAS_ORDEN_COMPRAS} orden={orden} onCambiar={onCambiarOrden} />
    </PanelFiltros>
  )
}
