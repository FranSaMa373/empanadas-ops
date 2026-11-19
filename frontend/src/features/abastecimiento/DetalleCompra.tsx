import type { ReactNode } from 'react'
import { formatPesos } from '../../shared/lib/dinero'
import { formatFecha, formatInstante } from '../../shared/lib/fechas'
import { Insignia } from '../../shared/ui/Insignia'
import { Cabecera, CabeceraTabla, Celda, Fila, GrupoFilas } from '../../shared/ui/Tabla'
import type { CompraDetalle } from './abastecimientoApi'
import { nombreOrigen } from './comprasVista'
import { formatCantidad, formatCostoUnitario } from './unidades'

/** The read-only body of DetalleCompraDialogo: the purchase's data and its items. */

export function DatosCompra({ compra }: { compra: CompraDetalle }) {
  return (
    <dl className="grid grid-cols-2 gap-x-4 gap-y-3 rounded-control bg-page p-3 sm:grid-cols-3 sm:gap-x-6">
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
    </dl>
  )
}

function Dato({ etiqueta, children }: { etiqueta: string; children: ReactNode }) {
  return (
    <div className="min-w-0">
      <dt className="text-xs font-semibold tracking-wider text-soft uppercase">{etiqueta}</dt>
      <dd className="mt-0.5 break-words">{children}</dd>
    </div>
  )
}

export function ItemsCompra({ compra }: { compra: CompraDetalle }) {
  return (
    <section aria-labelledby="titulo-items-detalle">
      <h3 id="titulo-items-detalle" className="mb-1.5 text-lg font-semibold">
        {`Ítems de la compra (${compra.items.length})`}
      </h3>
      {/* The table primitives without their panel: a dialog is already a panel. Stacks below 640px. */}
      <table role="table" className="w-full border-collapse text-left text-base max-sm:block">
        <CabeceraTabla>
          <Fila>
            <Cabecera lado="principal">Insumo</Cabecera>
            <Cabecera>Cantidad</Cabecera>
            <Cabecera>Costo unitario</Cabecera>
            <Cabecera>Costo del ítem</Cabecera>
          </Fila>
        </CabeceraTabla>
        {compra.items.map((item) => {
          const unitario = item.costoUnitario == null ? null : formatCostoUnitario(item.costoUnitario, item.unidadBase)
          return (
            <GrupoFilas key={item.insumoId}>
              <Fila className="max-sm:px-0!">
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
                <Celda etiqueta="Costo del ítem" className="dinero font-semibold">
                  {formatPesos(item.costoCentavos)}
                </Celda>
              </Fila>
            </GrupoFilas>
          )
        })}
      </table>
    </section>
  )
}
