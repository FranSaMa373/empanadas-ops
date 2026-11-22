import { Link, type To } from 'react-router'
import { cn } from '../../shared/lib/cn'
import { direccionDe, type Orden } from '../../shared/lib/orden'
import { estadoModal } from '../../shared/lib/useCerrarModal'
import { Cabecera, CabeceraOrdenable, CabeceraTabla, Celda, Fila, GrupoFilas, Tabla } from '../../shared/ui/Tabla'
import { AccionesProducto, type ListaProps } from './AccionesProducto'
import { EstadoProducto, NombreCorto, StockProducto } from './CeldasProducto'
import { CostoProducto } from './CostoProducto'
import type { ProductoResumen } from './productosApi'

type TablaProps = ListaProps & {
  orden: Orden<'nombre'>
  onOrdenar: () => void
  /** The product shown in the side panel (desktop only); null below 1024px. */
  seleccionadoId: number | null
  /** Where a click on the name goes: the side panel's `?sel=` on desktop, the detail dialog below. */
  destino: (producto: ProductoResumen) => { to: To; modal: boolean }
}

/** Shown in the side panel (desktop) or only in the table (between 640 and 1024px, no panel there). */
const SOLO_SIN_PANEL = 'lg:hidden'
/** The comanda tag: below 768px the row actions need its room (the detail shows it). */
const COMANDA = 'max-md:hidden'
/** The stock column: the panel shows it too, so it steps aside while the panel is narrow (1024–1280px). */
const STOCK = 'lg:max-xl:hidden'

/**
 * Sorted by name only (see ProductosPage). The name is a link covering the whole row (direction B,
 * artboard 04): on desktop it selects the product for the side panel, below it opens the detail dialog.
 * Between 640 and 1024px there is no panel, so the row keeps its action buttons.
 */
export function TablaProductos({ lista, acciones, orden, onOrdenar, seleccionadoId, destino }: TablaProps) {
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
          <Cabecera className={STOCK}>Stock</Cabecera>
          <Cabecera>Costo de receta</Cabecera>
          <Cabecera>Estado</Cabecera>
          <Cabecera className={SOLO_SIN_PANEL}>Acciones</Cabecera>
        </Fila>
      </CabeceraTabla>

      {lista.map((producto) => {
        const seleccionado = producto.id === seleccionadoId
        const { to, modal } = destino(producto)
        return (
          <GrupoFilas
            key={producto.id}
            className={cn(!producto.activo && 'text-soft', seleccionado && 'bg-wash sm:hover:bg-wash')}
          >
            <Fila className="relative">
              <Celda etiqueta="Producto" lado="principal">
                <Link
                  to={to}
                  state={modal ? estadoModal : undefined}
                  replace={!modal}
                  aria-current={seleccionado ? 'true' : undefined}
                  className={cn(
                    'font-semibold outline-none',
                    // The link's box covers the row, so the whole row is the target; its ring is the row's.
                    "after:absolute after:inset-0 after:rounded-sm after:content-[''] focus-visible:after:outline-2 focus-visible:after:-outline-offset-3 focus-visible:after:outline-focus",
                    seleccionado ? 'text-bordo' : producto.activo ? 'text-ink' : 'text-soft',
                  )}
                >
                  {producto.nombre}
                </Link>
              </Celda>
              <Celda etiqueta="En la comanda" lado="identidad" className={COMANDA}>
                <NombreCorto nombreCorto={producto.nombreCorto} />
              </Celda>
              <Celda etiqueta="Stock" className={cn('dinero', STOCK)}>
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
              <Celda className={cn('py-1', SOLO_SIN_PANEL)}>
                <div className="relative z-[1]">
                  <AccionesProducto producto={producto} acciones={acciones} conVerDetalles={false} />
                </div>
              </Celda>
            </Fila>
          </GrupoFilas>
        )
      })}
    </Tabla>
  )
}
