import { cn } from '../../shared/lib/cn'
import { direccionDe, type Orden } from '../../shared/lib/orden'
import { Cabecera, CabeceraOrdenable, CabeceraTabla, Celda, Fila, GrupoFilas, Tabla } from '../../shared/ui/Tabla'
import { AccionesInsumo, type ListaProps } from './AccionesInsumo'
import { CostoInsumo, DiaActualizado, Inactivo, StockInsumo } from './CeldasInsumo'
import type { CampoOrdenInsumos } from './insumosVista'

/**
 * "Stock" sits left of "Costo": other data left of money. No "Unidad" column: the stock already
 * says "58 kg" and the unit is in "Ver detalles" (a "Gramos" column next to "58 kg" confused).
 */
type TablaProps = ListaProps & {
  orden: Orden<CampoOrdenInsumos>
  onOrdenar: (campo: CampoOrdenInsumos) => void
}

export function TablaInsumos({ lista, nuevos, acciones, orden, onOrdenar }: TablaProps) {
  const ordenable = (campo: CampoOrdenInsumos) => ({
    direccion: direccionDe(orden, campo),
    onOrdenar: () => onOrdenar(campo),
  })
  return (
    <Tabla aria-label="Insumos" soloEscritorio>
      <CabeceraTabla>
        <Fila>
          <CabeceraOrdenable lado="principal" {...ordenable('nombre')}>
            Insumo
          </CabeceraOrdenable>
          <Cabecera>Stock</Cabecera>
          <CabeceraOrdenable {...ordenable('costo')}>Costo</CabeceraOrdenable>
          <CabeceraOrdenable {...ordenable('actualizado')}>Actualización</CabeceraOrdenable>
          <Cabecera>Acciones</Cabecera>
        </Fila>
      </CabeceraTabla>

      {lista.map((insumo) => (
        <GrupoFilas key={insumo.id} className={cn(!insumo.activo && 'bg-page text-soft')}>
          <Fila>
            <Celda etiqueta="Insumo" lado="principal" className="font-semibold sm:whitespace-normal">
              <span className="inline-flex flex-wrap items-center gap-x-2 gap-y-1">
                {insumo.nombre}
                {!insumo.activo && <Inactivo />}
              </span>
            </Celda>
            <Celda etiqueta="Stock" className="dinero">
              <StockInsumo insumo={insumo} acciones={acciones} />
            </Celda>
            {/* May wrap: "Cambió desde tu última visita" goes under the figure. */}
            <Celda etiqueta="Costo" className="sm:whitespace-normal">
              <CostoInsumo insumo={insumo} cambio={nuevos.has(insumo.id)} />
            </Celda>
            <Celda etiqueta="Actualización" className="dinero text-soft">
              <DiaActualizado insumo={insumo} />
            </Celda>
            <Celda className="py-1">
              <AccionesInsumo insumo={insumo} acciones={acciones} />
            </Celda>
          </Fila>
        </GrupoFilas>
      ))}
    </Tabla>
  )
}
