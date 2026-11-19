import type { ColumnaOrden } from '../../shared/lib/orden'
import type { Insumo } from './abastecimientoApi'

/** The Estado filter of Compras as it reads in the URL; vigentes when absent. */
export type EstadoFiltroCompras = 'vigentes' | 'anuladas' | 'todas'

/** Sorted by the server (the list is paginated); without `orden` in the URL, newest first as always. */
export type CampoOrdenCompras = 'fecha' | 'codigo' | 'proveedor' | 'total'
export const COLUMNAS_ORDEN_COMPRAS: readonly ColumnaOrden<CampoOrdenCompras>[] = [
  { campo: 'fecha', etiqueta: 'Fecha', desc: 'más nuevas primero', asc: 'más viejas primero' },
  { campo: 'codigo', etiqueta: 'Código', desc: 'de mayor a menor', asc: 'de menor a mayor' },
  { campo: 'proveedor', etiqueta: 'Proveedor', desc: 'de la Z a la A', asc: 'de la A a la Z' },
  { campo: 'total', etiqueta: 'Total', desc: 'de mayor a menor', asc: 'de menor a mayor' },
]

/** "1 ítem", "3 ítems" */
export function formatCantidadItems(cantidad: number): string {
  return `${cantidad} ${cantidad === 1 ? 'ítem' : 'ítems'}`
}

/** "Carga manual" / "Cargada por el asistente" */
export function nombreOrigen(origen: 'MANUAL' | 'ASISTENTE'): string {
  return origen === 'ASISTENTE' ? 'Cargada por el asistente' : 'Carga manual'
}

/** One bar of the "Gasto por mes" chart; `mes` is "2026-11". */
export type GastoMensual = { mes: string; centavos: number; compras: number }

export type ResumenInsumos = { activos: number; sinCosto: number; actualizadosSemana: number }

const SIETE_DIAS_MS = 7 * 24 * 60 * 60 * 1000

export function resumenInsumos(insumos: Insumo[], ahora: number): ResumenInsumos {
  let sinCosto = 0
  let actualizadosSemana = 0
  for (const insumo of insumos) {
    if (insumo.costoUnitario == null) sinCosto++
    if (insumo.costoActualizadoEn) {
      const instante = Date.parse(insumo.costoActualizadoEn)
      if (!Number.isNaN(instante) && ahora - instante <= SIETE_DIAS_MS) actualizadosSemana++
    }
  }
  return { activos: insumos.length, sinCosto, actualizadosSemana }
}
