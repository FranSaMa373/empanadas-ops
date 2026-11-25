import type { Orden } from '../../shared/lib/orden'
import { OrdenarPor, PanelFiltros } from '../../shared/ui/Filtros'
import { Select } from '../../shared/ui/Select'
import { COLUMNAS_ORDEN_COSTOS, type CampoOrdenCostos, type FiltrosCostos } from './costosVista'
import { etiquetaCategoria, etiquetaFrecuencia, type Categoria, type Frecuencia } from './finanzasApi'

type Props = {
  /** The panel's id (the "Filtros" button controls it); the fields' ids derive from it. */
  id: string
  filtros: FiltrosCostos
  /** Writes one filter to the URL. */
  fijar: (clave: string, valor: string) => void
  orden: Orden<CampoOrdenCostos>
  onCambiarOrden: (orden: Orden<CampoOrdenCostos>) => void
}

const categorias = Object.keys(etiquetaCategoria) as Categoria[]
const frecuencias = Object.keys(etiquetaFrecuencia) as Frecuencia[]

/** The "Filtros" panel of Costos fijos: category, frequency and the order (search and status are in the toolbar). */
export function FiltrosCostosPanel({ id, filtros, fijar, orden, onCambiarOrden }: Props) {
  return (
    <PanelFiltros id={id}>
      <div className="space-y-1">
        <label htmlFor={`${id}-categoria`} className="block text-sm font-semibold">
          Categoría
        </label>
        <Select id={`${id}-categoria`} value={filtros.categoria} onChange={(e) => fijar('categoria', e.target.value)}>
          <option value="">Todas</option>
          {categorias.map((c) => (
            <option key={c} value={c}>
              {etiquetaCategoria[c]}
            </option>
          ))}
        </Select>
      </div>
      <div className="space-y-1">
        <label htmlFor={`${id}-frecuencia`} className="block text-sm font-semibold">
          Frecuencia
        </label>
        <Select id={`${id}-frecuencia`} value={filtros.frecuencia} onChange={(e) => fijar('frecuencia', e.target.value)}>
          <option value="">Todas</option>
          {frecuencias.map((f) => (
            <option key={f} value={f}>
              {etiquetaFrecuencia[f]}
            </option>
          ))}
        </Select>
      </div>
      <OrdenarPor id={`${id}-orden`} columnas={COLUMNAS_ORDEN_COSTOS} orden={orden} onCambiar={onCambiarOrden} />
    </PanelFiltros>
  )
}
