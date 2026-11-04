import type { Insumo } from './abastecimientoApi'

/**
 * "N.º 000123" without the prefix. The number people see is the purchase's
 * business code (`codigo`), shared by every version of an edited purchase;
 * the database id is never shown.
 */
export function formatNumero(codigo: number): string {
  return String(codigo).padStart(6, '0')
}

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
