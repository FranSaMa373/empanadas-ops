/** Lowercase and strip accents, so "azúcar" matches "azucar" and "AZUCAR". */
export function normalizar(texto: string): string {
  return texto
    .normalize('NFD')
    .replace(/\p{Diacritic}/gu, '')
    .toLowerCase()
    .trim()
}

/**
 * Whether another item already has this name, compared like the backend's unique index
 * (`lower(nombre)`, surrounding spaces ignored): case-insensitive, accents count, `id` itself excluded.
 */
export function nombreEnUso(nombre: string, id: number, otros: readonly { id: number; nombre: string }[]): boolean {
  const buscado = nombre.trim().toLowerCase()
  return otros.some((otro) => otro.id !== id && otro.nombre.trim().toLowerCase() === buscado)
}
