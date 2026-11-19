import { formatPesos } from '../../shared/lib/dinero'
import { formatFecha } from '../../shared/lib/fechas'
import { cn } from '../../shared/lib/cn'
import { direccionDe, type Orden } from '../../shared/lib/orden'
import { Cabecera, CabeceraOrdenable, CabeceraTabla, Celda, Fila, GrupoFilas, Tabla } from '../../shared/ui/Tabla'
import { AccionesCompra, type ListaProps } from './AccionesCompra'
import { EstadoCompra } from './CeldasCompra'
import type { CampoOrdenCompras } from './comprasVista'

type TablaProps = ListaProps & { orden: Orden<CampoOrdenCompras>; onOrdenar: (campo: CampoOrdenCompras) => void }

export function TablaCompras({ lista, orden, onOrdenar, ...acciones }: TablaProps) {
  const ordenable = (campo: CampoOrdenCompras) => ({ direccion: direccionDe(orden, campo), onOrdenar: () => onOrdenar(campo) })
  return (
    <Tabla aria-label="Compras" soloEscritorio>
      <CabeceraTabla>
        <Fila>
          <CabeceraOrdenable lado="identidad" {...ordenable('codigo')}>
            Código
          </CabeceraOrdenable>
          <CabeceraOrdenable lado="principal" {...ordenable('proveedor')}>
            Proveedor
          </CabeceraOrdenable>
          <Cabecera>Ítems</Cabecera>
          <CabeceraOrdenable {...ordenable('total')}>Total</CabeceraOrdenable>
          <CabeceraOrdenable {...ordenable('fecha')}>Fecha</CabeceraOrdenable>
          <Cabecera>Estado</Cabecera>
          <Cabecera>Acciones</Cabecera>
        </Fila>
      </CabeceraTabla>

      {lista.map((compra) => (
        <GrupoFilas key={compra.id} className={cn(compra.anulada && 'bg-page text-soft')}>
          <Fila>
            <Celda etiqueta="Código" lado="identidad" className="dinero font-semibold whitespace-nowrap">
              {compra.codigoVisible}
            </Celda>
            <Celda etiqueta="Proveedor" lado="principal" className="break-words">
              {compra.proveedor ?? <span className="text-soft">Sin proveedor</span>}
            </Celda>
            <Celda etiqueta="Ítems" className="dinero text-soft">
              {compra.cantidadItems}
            </Celda>
            <Celda etiqueta="Total">
              <span className={cn('dinero font-semibold', compra.anulada && 'line-through')}>
                {formatPesos(compra.totalCentavos)}
              </span>
            </Celda>
            <Celda etiqueta="Fecha" className="dinero">
              {formatFecha(compra.fecha)}
            </Celda>
            <Celda etiqueta="Estado">
              <EstadoCompra anulada={compra.anulada} />
            </Celda>
            <Celda className="py-1">
              <AccionesCompra compra={compra} {...acciones} />
            </Celda>
          </Fila>
        </GrupoFilas>
      ))}
    </Tabla>
  )
}
