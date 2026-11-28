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

export type NivelStock = { tono: 'hay' | 'pocas' | 'sin' | 'pasado'; texto: string }

/** Under a dozen left: the stock line turns orange (S11 of ajustes-pedidos). */
export const POCAS = 12

/**
 * Today's stock of a product minus what this order already has (S11 of ajustes-pedidos): "Stock: x",
 * orange under a dozen, "Sin stock" at 0 and "Stock: -3" in red when the order goes over it.
 * Information only (S3): the manual screen may go over it; the shortfall is produced on the spot.
 */
export function nivelStock(stock: number, pedidas: number): NivelStock {
  const queda = stock - pedidas
  if (queda < 0) return { tono: 'pasado', texto: `Stock: ${queda}` }
  if (queda === 0) return { tono: 'sin', texto: 'Sin stock' }
  return { tono: queda < POCAS ? 'pocas' : 'hay', texto: `Stock: ${queda}` }
}

/** Pickup times are offered every 5 minutes (S13 of ajustes-pedidos). */
export const MINUTOS_POR_HORARIO = 5

function aMinutos(hhmm: string): number {
  const [h, m] = hhmm.split(':').map(Number)
  return h * 60 + m
}

function aHora(minutos: number): string {
  return `${String(Math.floor(minutos / 60)).padStart(2, '0')}:${String(minutos % 60).padStart(2, '0')}`
}

/**
 * The pickup slots: every 5-minute mark inside today's intervals (both ends included) after now,
 * merged with the server's list, sorted. Without a clock or intervals it keeps the server's list.
 */
export function horariosCada5(
  jornada: { desde: string; hasta: string }[],
  ahora: string | undefined,
  delServidor: string[],
): string[] {
  const horarios = new Set(delServidor)
  if (ahora) {
    const despuesDe = aMinutos(ahora)
    for (const { desde, hasta } of jornada) {
      const fin = aMinutos(hasta)
      for (let m = aMinutos(desde); m <= fin; m += MINUTOS_POR_HORARIO) {
        if (m > despuesDe) horarios.add(aHora(m))
      }
    }
  }
  return [...horarios].sort((a, b) => aMinutos(a) - aMinutos(b))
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
  if (retiro === null) return 'Elegí la hora o Mostrador.'
  return ''
}

export function plural(n: number, singular: string, pluralTexto = `${singular}s`): string {
  return `${n} ${n === 1 ? singular : pluralTexto}`
}
