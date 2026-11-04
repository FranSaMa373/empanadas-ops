/** Lowercase and strip accents, so "azúcar" matches "azucar" and "AZUCAR". */
export function normalizar(texto: string): string {
  return texto
    .normalize('NFD')
    .replace(/\p{Diacritic}/gu, '')
    .toLowerCase()
    .trim()
}
