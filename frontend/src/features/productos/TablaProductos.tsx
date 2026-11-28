import { Link } from 'react-router'
import { cn } from '../../shared/lib/cn'
import { direccionDe, type Orden } from '../../shared/lib/orden'
import { estadoModal } from '../../shared/lib/useCerrarModal'
import { Cabecera, CabeceraOrdenable, CabeceraTabla, Celda, Fila, GrupoFilas, Tabla } from '../../shared/ui/Tabla'
import { AccionesProducto, type ListaProps } from './AccionesProducto'
import { EstadoProducto, NombreCorto, StockProducto } from './CeldasProducto'
import { CostoProducto } from './CostoProducto'

type TablaProps = ListaProps & { orden: Orden<'nombre'>; onOrdenar: () => void }

/** The comanda tag: below 768px the row actions need its room (the detail dialog shows it). */
const COMANDA = 'max-md:hidden'

/**
 * Sorted by name only (see ProductosPage). The name is a link covering the whole row: it opens
 * /productos/:id, the detail dialog, like the "Ver detalles" action.
 */
export function TablaProductos({ lista, acciones, orden, onOrdenar }: TablaProps) {
  return (
    <Tabla aria-label="Productos" soloEscritorio>
      <CabeceraTabla>
        <Fila>
          <CabeceraOrdenable lado="principal" direccion={direccionDe(orden, 'nombre')} onOrdenar={onOrdenar}>
            Producto
          </CabeceraOrdenable>
          <Cabecera lado="identidad" className={COMANDA}>
            En la comanda
          </Cabecera>
          <Cabecera>Stock</Cabecera>
          <Cabecera>Costo de receta</Cabecera>
          <Cabecera>Estado</Cabecera>
          <Cabecera>Acciones</Cabecera>
        </Fila>
      </CabeceraTabla>

      {lista.map((producto) => (
        <GrupoFilas key={producto.id} className={cn(!producto.activo && 'text-soft')}>
          <Fila className="relative">
            <Celda etiqueta="Producto" lado="principal">
              <Link
                to={{ pathname: `/productos/${producto.id}`, search: acciones.search }}
                state={estadoModal}
                className={cn(
                  'font-semibold outline-none',
                  // The link's box covers the row, so the whole row is the target; its ring is the row's.
                  "after:absolute after:inset-0 after:rounded-sm after:content-[''] focus-visible:after:outline-2 focus-visible:after:-outline-offset-3 focus-visible:after:outline-focus",
                  producto.activo ? 'text-ink' : 'text-soft',
                )}
              >
                {producto.nombre}
              </Link>
            </Celda>
            <Celda etiqueta="En la comanda" lado="identidad" className={COMANDA}>
              <NombreCorto nombreCorto={producto.nombreCorto} />
            </Celda>
            <Celda etiqueta="Stock" className="dinero">
              <StockProducto producto={producto} acciones={acciones} />
            </Celda>
            <Celda etiqueta="Costo de receta">
              {/* Above the row link: the "Incompleto" pill has its own tooltip. */}
              <span className="relative z-[1]">
                <CostoProducto
                  estado={producto.estadoCosto}
                  costoCentavos={producto.costoCentavos}
                  insumosSinCosto={producto.insumosSinCosto}
                />
              </span>
            </Celda>
            <Celda etiqueta="Estado">
              <EstadoProducto activo={producto.activo} />
            </Celda>
            <Celda className="py-1">
              <div className="relative z-[1]">
                <AccionesProducto producto={producto} acciones={acciones} />
              </div>
            </Celda>
          </Fila>
        </GrupoFilas>
      ))}
    </Tabla>
  )
}
