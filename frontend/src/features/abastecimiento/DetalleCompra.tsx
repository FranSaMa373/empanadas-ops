import { formatPesos } from '../../shared/lib/dinero'
import { formatFecha, formatInstante } from '../../shared/lib/fechas'
import { Dato, Datos, TituloSeccion } from '../../shared/ui/Dialog'
import { Insignia } from '../../shared/ui/Insignia'
import { Cabecera, CabeceraTabla, Celda, Fila, GrupoFilas, Tabla } from '../../shared/ui/Tabla'
import type { CompraDetalle } from './abastecimientoApi'
import { nombreOrigen } from './comprasVista'
import { formatCantidad, formatCostoUnitario } from './unidades'

/** The read-only body of DetalleCompraDialogo: the purchase's data and its items. */

export function DatosCompra({ compra }: { compra: CompraDetalle }) {
  return (
    <Datos>
      <Dato etiqueta="Fecha">
        <span className="dinero">{formatFecha(compra.fecha)}</span>
      </Dato>
      <Dato etiqueta="Proveedor">{compra.proveedor ?? <span className="text-soft">Sin proveedor</span>}</Dato>
      <Dato etiqueta="Estado">
        {compra.anulada ? <Insignia tono="apagada">Anulada</Insignia> : <Insignia tono="ok">Vigente</Insignia>}
      </Dato>
      <Dato etiqueta="Cargada el">
        <span className="dinero">{formatInstante(compra.cargadaEn)}</span>
      </Dato>
      <Dato etiqueta="Origen">{nombreOrigen(compra.origen)}</Dato>
    </Datos>
  )
}

export function ItemsCompra({ compra }: { compra: CompraDetalle }) {
  return (
    <section aria-labelledby="titulo-items-detalle">
      <TituloSeccion id="titulo-items-detalle">{`Ítems (${compra.items.length})`}</TituloSeccion>
      {/* The shared quiet table, the same as the recipe's in a product's details. Stacks below 640px. */}
      <Tabla aria-labelledby="titulo-items-detalle">
        <CabeceraTabla>
          <Fila>
            <Cabecera lado="principal">Insumo</Cabecera>
            <Cabecera>Cantidad</Cabecera>
            <Cabecera>Costo unitario</Cabecera>
            <Cabecera>Subtotal</Cabecera>
          </Fila>
        </CabeceraTabla>
        {compra.items.map((item) => {
          const unitario = item.costoUnitario == null ? null : formatCostoUnitario(item.costoUnitario, item.unidadBase)
          return (
            <GrupoFilas key={item.insumoId}>
              <Fila>
                <Celda etiqueta="Insumo" lado="principal" className="font-medium break-words">
                  {item.insumoNombre}
                </Celda>
                <Celda etiqueta="Cantidad" className="dinero">
                  {formatCantidad(item.cantidad, item.unidadBase)}
                </Celda>
                <Celda etiqueta="Costo unitario" className="dinero">
                  {unitario ? (
                    <>
                      {unitario.principal}
                      {unitario.detalle && <span className="block text-xs text-soft">{unitario.detalle}</span>}
                    </>
                  ) : (
                    <span className="text-soft">—</span>
                  )}
                </Celda>
                <Celda etiqueta="Subtotal" className="dinero">
                  {formatPesos(item.costoCentavos)}
                </Celda>
              </Fila>
            </GrupoFilas>
          )
        })}
      </Tabla>
    </section>
  )
}
