import { formatPesosPrecisos, formatPesos } from '../../shared/lib/dinero'
import type { UnidadBase, UnidadCompra } from './abastecimientoApi'

/** Same rule as the backend's UnidadCompra: which purchase units each base unit accepts. */
export const unidadesDeCompra: Record<UnidadBase, UnidadCompra[]> = {
  GRAMO: ['KILOGRAMO', 'GRAMO'],
  MILILITRO: ['LITRO', 'MILILITRO'],
  UNIDAD: ['UNIDAD'],
}

export const nombreUnidad: Record<UnidadCompra, string> = {
  KILOGRAMO: 'kg',
  GRAMO: 'g',
  LITRO: 'l',
  MILILITRO: 'ml',
  UNIDAD: 'u',
}

export const nombreUnidadBase: Record<UnidadBase, string> = {
  GRAMO: 'Gramos (se compra por kg o g)',
  MILILITRO: 'Mililitros (se compra por l o ml)',
  UNIDAD: 'Unidades',
}

const cantidad = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 4 })

/** 1500 g -> "1,5 kg"; 250 g -> "250 g"; 15 u -> "15 u". Reads like the ticket. */
export function formatCantidad(enBase: number, unidad: UnidadBase): string {
  if (unidad === 'UNIDAD') return `${cantidad.format(enBase)} u`
  const [chica, grande] = unidad === 'GRAMO' ? ['g', 'kg'] : ['ml', 'l']
  return enBase >= 1000 ? `${cantidad.format(enBase / 1000)} ${grande}` : `${cantidad.format(enBase)} ${chica}`
}

/**
 * The API gives centavos per base unit (gram, ml, unit). The owner thinks in
 * kg and liters, so show that first and the per-gram value as detail.
 */
export function formatCostoUnitario(centavosPorUnidadBase: number, unidad: UnidadBase) {
  if (unidad === 'UNIDAD') {
    return { principal: `${formatPesos(centavosPorUnidadBase)} / u`, detalle: null }
  }
  const [chica, grande] = unidad === 'GRAMO' ? ['g', 'kg'] : ['ml', 'l']
  return {
    principal: `${formatPesos(centavosPorUnidadBase * 1000)} / ${grande}`,
    detalle: `${formatPesosPrecisos(centavosPorUnidadBase)} / ${chica}`,
  }
}
