import type { Orden } from '../../shared/lib/orden'
import { Field } from '../../shared/ui/Field'
import { OrdenarPor, PanelFiltros } from '../../shared/ui/Filtros'
import { Select } from '../../shared/ui/Select'
import { COLUMNAS_ORDEN_INSUMOS, etiquetaUnidadBase, type CampoOrdenInsumos, type FiltrosInsumos } from './insumosVista'

type Props = {
  /** The panel's id (the "Filtros" button controls it); the fields' ids derive from it. */
  id: string
  filtros: FiltrosInsumos
  /** Writes one filter to the URL. */
  fijar: (clave: string, valor: string) => void
  orden: Orden<CampoOrdenInsumos>
  onCambiarOrden: (orden: Orden<CampoOrdenInsumos>) => void
}

/** The "Filtros" panel of Insumos: search, unit, cost, status and the order (for phones, where there are no headers). */
export function FiltrosInsumosPanel({ id, filtros, fijar, orden, onCambiarOrden }: Props) {
  return (
    <PanelFiltros id={id}>
      <Field label="Buscar" placeholder="Nombre del insumo" value={filtros.q} onChange={(e) => fijar('q', e.target.value)} />
      <div className="space-y-1">
        <label htmlFor={`${id}-unidad`} className="block text-sm font-semibold">
          Unidad
        </label>
        <Select id={`${id}-unidad`} value={filtros.unidad} onChange={(e) => fijar('unidad', e.target.value)}>
          <option value="">Todas</option>
          {(Object.keys(etiquetaUnidadBase) as Array<keyof typeof etiquetaUnidadBase>).map((u) => (
            <option key={u} value={u}>
              {etiquetaUnidadBase[u]}
            </option>
          ))}
        </Select>
      </div>
      <div className="space-y-1">
        <label htmlFor={`${id}-costo`} className="block text-sm font-semibold">
          Costo
        </label>
        <Select id={`${id}-costo`} value={filtros.costo} onChange={(e) => fijar('costo', e.target.value)}>
          <option value="">Todos</option>
          <option value="con">Con costo</option>
          <option value="sin">Sin costo</option>
        </Select>
      </div>
      <div className="space-y-1">
        <label htmlFor={`${id}-estado`} className="block text-sm font-semibold">
          Estado
        </label>
        <Select id={`${id}-estado`} value={filtros.estado} onChange={(e) => fijar('estado', e.target.value)}>
          <option value="">Activos</option>
          <option value="inactivos">Inactivos</option>
          <option value="todos">Todos</option>
        </Select>
      </div>
      <OrdenarPor id={`${id}-orden`} columnas={COLUMNAS_ORDEN_INSUMOS} orden={orden} onCambiar={onCambiarOrden} />
    </PanelFiltros>
  )
}
