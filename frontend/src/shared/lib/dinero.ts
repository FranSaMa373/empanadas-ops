/**
 * Money helpers. The API always speaks in centavos (integers); only the UI
 * shows pesos. Formatting lives here, in one place.
 */

const pesos = new Intl.NumberFormat('es-AR', {
  style: 'currency',
  currency: 'ARS',
  maximumFractionDigits: 0,
})

const pesosConCentavos = new Intl.NumberFormat('es-AR', {
  style: 'currency',
  currency: 'ARS',
  minimumFractionDigits: 2,
  maximumFractionDigits: 4,
})

/** 1_000_000 centavos -> "$ 10.000" */
export function formatPesos(centavos: number): string {
  return pesos.format(centavos / 100)
}

/** Small unit costs need decimals: 35 centavos per gram -> "$ 0,35". */
export function formatPesosPrecisos(centavos: number): string {
  return pesosConCentavos.format(centavos / 100)
}

const paraEditar = new Intl.NumberFormat('es-AR', { minimumFractionDigits: 0, maximumFractionDigits: 2 })

/** A stored amount as an input's starting text: 150_050 centavos -> "1.500,5"; parsePesos reads it back. */
export function pesosParaEditar(centavos: number): string {
  return paraEditar.format(centavos / 100)
}

/**
 * Parses what a person types as pesos into centavos.
 * Accepts the Argentine format: "10.000", "10000", "10.000,50", "$ 1.500".
 * Returns null if it is not a valid positive amount.
 */
export function parsePesos(texto: string): number | null {
  const limpio = texto.replace(/[$\s]/g, '').replace(/\./g, '').replace(',', '.')
  if (!/^\d+(\.\d{1,2})?$/.test(limpio)) return null

  const centavos = Math.round(Number(limpio) * 100)
  return centavos > 0 ? centavos : null
}
