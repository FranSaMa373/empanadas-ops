import type { CotizacionPedido, LineaPedido, ProductoToma } from '../pedidosApi'

/** Horno and Frita of one product in the order being taken (S7: the same product may carry both). */
export type Cuenta = { h: number; f: number }
export type Cantidades = Record<number, Cuenta>
/** null = not chosen yet (printing blocked), 'mostrador' = no time, else a "HH:mm" slot. */
export type Retiro = null | 'mostrador' | string
export type Columna = 'h' | 'f'

export const MOSTRADOR = 'mostrador'

export function pedidasDe(cantidades: Cantidades, id: number): number {
  const c = cantidades[id]
  return c ? c.h + c.f : 0
}

export function totales(cantidades: Cantidades): { horno: number; fritas: number; total: number } {
  let horno = 0
  let fritas = 0
  for (const c of Object.values(cantidades)) {
    horno += c.h
    fritas += c.f
  }
  return { horno, fritas, total: horno + fritas }
}

/** Lines for the API, in the screen's product order, without 0/0 rows. */
export function lineasDe(cantidades: Cantidades, productos: ProductoToma[]): LineaPedido[] {
  return productos
    .filter((p) => pedidasDe(cantidades, p.id) > 0)
    .map((p) => ({ productoId: p.id, horno: cantidades[p.id].h, frita: cantidades[p.id].f }))
}

export function sumar(cantidades: Cantidades, id: number, columna: Columna, delta: number): Cantidades {
  const actual = cantidades[id] ?? { h: 0, f: 0 }
  const valor = Math.max(0, actual[columna] + delta)
  const nueva = { ...actual, [columna]: valor }
  const resto = { ...cantidades }
  if (nueva.h === 0 && nueva.f === 0) delete resto[id]
  else resto[id] = nueva
  return resto
}

export type NivelStock = { tono: 'mucho' | 'hay' | 'pocas' | 'apagado' | 'pasado'; texto: string }

/**
 * Today's stock of a product minus what this order already has. Information only (S3): the manual
 * screen may go over it ("Descuenta y deja pasarse"); the shortfall is produced when it prints.
 */
export function nivelStock(stock: number, pedidas: number): NivelStock {
  const queda = stock - pedidas
  if (queda < 0) return { tono: 'pasado', texto: `Te pasaste por ${-queda}` }
  if (stock <= 0) return { tono: 'apagado', texto: 'No hay hoy' }
  if (queda === 0) return { tono: 'apagado', texto: 'Anotaste todas' }
  if (queda >= 30) return { tono: 'mucho', texto: `Hay mucho: ${queda}` }
  if (queda >= 10) return { tono: 'hay', texto: `Hay: ${queda}` }
  return { tono: 'pocas', texto: `Quedan pocas: ${queda}` }
}

/** What still blocks going on to step 2 (L14), or '' when it can. */
export function faltaParaSeguir(cantidad: number): string {
  return cantidad === 0 ? 'Anotá al menos una empanada.' : ''
}

/** The price charged: the combo's or, with "Quitar combo", by unit. 0 while there is nothing to price. */
export function totalCobrado(cantidad: number, cotizacion: CotizacionPedido | undefined, sinCombo: boolean): number {
  if (cantidad === 0 || !cotizacion) return 0
  return sinCombo ? cotizacion.totalPorUnidad : cotizacion.total
}

/** "Docena ×2 + Media docena": the combos the automatic price applied. */
export function nombresCombos(cotizacion: CotizacionPedido): string {
  return cotizacion.combos.map((c) => (c.veces > 1 ? `${c.nombre} ×${c.veces}` : c.nombre)).join(' + ')
}

/** What still blocks printing (S1), or '' when it can print. */
export function faltaParaImprimir(cantidad: number, retiro: Retiro): string {
  if (cantidad === 0) return 'Anotá al menos una empanada.'
  if (retiro === null) return 'Falta la hora: elegila en la lista, o Mostrador.'
  return ''
}

export function plural(n: number, singular: string, pluralTexto = `${singular}s`): string {
  return `${n} ${n === 1 ? singular : pluralTexto}`
}
