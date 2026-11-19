import { cn } from '../../shared/lib/cn'
import { direccionDe, type Orden } from '../../shared/lib/orden'
import { Cabecera, CabeceraOrdenable, CabeceraTabla, Celda, Fila, GrupoFilas, Tabla } from '../../shared/ui/Tabla'
import { AccionesProducto, type ListaProps } from './AccionesProducto'
import { Inactivo, StockProducto } from './CeldasProducto'
import { CostoProducto } from './CostoProducto'

type TablaProps = ListaProps & { orden: Orden<'nombre'>; onOrdenar: () => void }

/** Sorted by name only (see ProductosPage); the other headers have no arrow. */
export function TablaProductos({ lista, acciones, orden, onOrdenar }: TablaProps) {
  return (
    <Tabla aria-label="Productos" soloEscritorio>
      <CabeceraTabla>
        <Fila>
          <CabeceraOrdenable lado="principal" direccion={direccionDe(orden, 'nombre')} onOrdenar={onOrdenar}>
            Producto
          </CabeceraOrdenable>
          <Cabecera>Stock</Cabecera>
          <Cabecera>Costo unitario</Cabecera>
          <Cabecera>Acciones</Cabecera>
        </Fila>
      </CabeceraTabla>

      {lista.map((producto) => (
        <GrupoFilas key={producto.id} className={cn(!producto.activo && 'bg-page text-soft')}>
          <Fila>
            <Celda etiqueta="Producto" lado="principal" className="font-semibold">
              <span className="inline-flex flex-wrap items-center gap-x-2 gap-y-1">
                {producto.nombre}
                {!producto.activo && <Inactivo />}
              </span>
            </Celda>
            <Celda etiqueta="Stock" className="dinero">
              <StockProducto producto={producto} acciones={acciones} />
            </Celda>
            <Celda etiqueta="Costo">
              <CostoProducto
                estado={producto.estadoCosto}
                costoCentavos={producto.costoCentavos}
                insumosSinCosto={producto.insumosSinCosto}
              />
            </Celda>
            <Celda className="py-1">
              <AccionesProducto producto={producto} acciones={acciones} />
            </Celda>
          </Fila>
        </GrupoFilas>
      ))}
    </Tabla>
  )
}
