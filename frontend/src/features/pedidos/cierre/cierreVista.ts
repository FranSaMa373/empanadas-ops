import { formatPesos, parsePesos } from '../../../shared/lib/dinero'

/** Counted − expected, in words: "sobran $ 500", "faltan $ 1.200" or "está justo". */
export function textoDiferencia(diferencia: number): string {
  if (diferencia > 0) return `sobran ${formatPesos(diferencia)}`
  if (diferencia < 0) return `faltan ${formatPesos(-diferencia)}`
  return 'está justo'
}

/**
 * What was counted, in centavos. Like parsePesos but 0 is valid (a night without cash); null
 * when empty or not an amount.
 */
export function parseContado(texto: string): number | null {
  if (/^[$\s]*0+(,0{1,2})?\s*$/.test(texto)) return 0
  return parsePesos(texto)
}
