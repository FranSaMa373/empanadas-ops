import type { UnidadBase } from '../abastecimiento/abastecimientoApi'

/** The base unit's short name: recipes are loaded in it, with no conversion. */
export const simboloUnidadBase: Record<UnidadBase, string> = {
  GRAMO: 'g',
  MILILITRO: 'ml',
  UNIDAD: 'u',
}

const cantidad = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 4 })
const cantidadEditable = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 4, useGrouping: false })

/** 100 g -> "100 g"; 2,5 u -> "2,5 u". Always in the base unit, as it was loaded. */
export function formatCantidadBase(enBase: number, unidad: UnidadBase): string {
  return `${cantidad.format(enBase)} ${simboloUnidadBase[unidad]}`
}

/** 2.5 -> "2,5": a quantity as the person would type it back. */
export function cantidadParaEditar(enBase: number): string {
  return cantidadEditable.format(enBase)
}

/** "1,5" or "1.5" -> 1.5; at most 4 decimals, like the column numeric(18,4). */
export function parseCantidad(texto: string): number | null {
  const normalizado = texto.trim().replace(',', '.')
  if (!/^\d+(\.\d{1,4})?$/.test(normalizado)) return null
  const valor = Number(normalizado)
  return valor > 0 ? valor : null
}

/** "12" -> 12; the recipe's yield is a whole number of empanadas, at least 1. */
export function parseRinde(texto: string): number | null {
  const limpio = texto.trim()
  if (!/^\d+$/.test(limpio)) return null
  const valor = Number(limpio)
  return valor >= 1 ? valor : null
}

/** "1 ingrediente", "3 ingredientes" */
export function formatIngredientes(cantidadIngredientes: number): string {
  return `${cantidadIngredientes} ${cantidadIngredientes === 1 ? 'ingrediente' : 'ingredientes'}`
}

/** "1 insumo sin compra", "2 insumos sin compra" */
export function formatSinCompra(insumos: number): string {
  return `${insumos} ${insumos === 1 ? 'insumo sin compra' : 'insumos sin compra'}`
}

/** "Rinde 1 empanada", "Rinde 12 empanadas" */
export function formatRinde(rinde: number): string {
  return `${rinde} ${rinde === 1 ? 'empanada' : 'empanadas'}`
}

/** Most letters of a short name: it must fit a cell of the 80 mm comanda (the backend checks it too). */
export const NOMBRE_CORTO_MAXIMO = 12
export const AYUDA_NOMBRE_CORTO = 'Hasta 12 letras, como en la comanda de papel: JyQ'

/** The same rule as the backend: trimmed, counted in letters (an accent is one). null = valid. */
export function errorNombreCorto(texto: string): string | null {
  return [...texto.trim()].length > NOMBRE_CORTO_MAXIMO
    ? `El nombre corto puede tener hasta ${NOMBRE_CORTO_MAXIMO} letras`
    : null
}
