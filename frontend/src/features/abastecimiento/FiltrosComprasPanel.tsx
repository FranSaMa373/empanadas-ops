import type { Orden } from '../../shared/lib/orden'
import { Field } from '../../shared/ui/Field'
import { OrdenarPor, PanelFiltros } from '../../shared/ui/Filtros'
import { Select } from '../../shared/ui/Select'
import { COLUMNAS_ORDEN_COMPRAS, type CampoOrdenCompras, type EstadoFiltroCompras } from './comprasVista'

type Props = {
  /** The panel's id (the "Filtros" button controls it); the fields' ids derive from it. */
  id: string
  /** What the person types in Buscar; the page sends it to the URL after a short pause. */
  texto: string
  onTexto: (texto: string) => void
  desde: string
  hasta: string
  estado: EstadoFiltroCompras
  /** Writes one filter to the URL (and goes back to the first page). */
  fijarFiltro: (clave: string, valor: string) => void
  orden: Orden<CampoOrdenCompras>
  onCambiarOrden: (orden: Orden<CampoOrdenCompras>) => void
}

/** The "Filtros" panel of Compras: search, dates, status and the order (for phones, where there are no headers). */
export function FiltrosComprasPanel({ id, texto, onTexto, desde, hasta, estado, fijarFiltro, orden, onCambiarOrden }: Props) {
  return (
    <PanelFiltros id={id}>
      <Field
        label="Buscar"
        placeholder="Proveedor, insumo o código (CO-12)"
        type="search"
        value={texto}
        onChange={(e) => onTexto(e.target.value)}
      />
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
      <div className="space-y-1">
        <label htmlFor={`${id}-estado`} className="block text-sm font-semibold">
          Estado
        </label>
        <Select
          id={`${id}-estado`}
          value={estado}
          onChange={(e) => fijarFiltro('estado', e.target.value === 'vigentes' ? '' : e.target.value)}
        >
          <option value="vigentes">Vigentes</option>
          <option value="anuladas">Anuladas</option>
          <option value="todas">Todas</option>
        </Select>
      </div>
      <OrdenarPor id={`${id}-orden`} columnas={COLUMNAS_ORDEN_COMPRAS} orden={orden} onCambiar={onCambiarOrden} />
    </PanelFiltros>
  )
}
