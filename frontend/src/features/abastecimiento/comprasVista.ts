import { normalizar } from '../../shared/lib/texto'
import type { Compra, Insumo } from './abastecimientoApi'

/**
 * What the owner sees as "a purchase".
 *
 * Editing a purchase makes the backend void the old one and register a new
 * one. To the user that is the SAME purchase: it keeps the number of the first
 * version of its chain and the replaced versions never show up anywhere.
 */
export type CompraVista = {
  compra: Compra
  /** The number shown: the id of the root of the chain (follows `reemplazaA` back). */
  numero: number
}

/** Follows `reemplazaA` back to the first version and returns its id. */
function numeroDeRaiz(compra: Compra, porId: Map<number, Compra>): number {
  const vistas = new Set([compra.id])
  let actual = compra
  while (actual.reemplazaA != null) {
    const previa = porId.get(actual.reemplazaA)
    if (!previa || vistas.has(previa.id)) return actual.reemplazaA
    vistas.add(previa.id)
    actual = previa
  }
  return actual.id
}

/** "N.º 000123" without the prefix: the serial as shown in lists and dialogs. */
export function formatNumero(numero: number): string {
  return String(numero).padStart(6, '0')
}

/** Current versions only (replaced ones are dropped), newest first. Voided ones included. */
export function comprasVisibles(todas: Compra[]): CompraVista[] {
  const porId = new Map(todas.map((c) => [c.id, c]))
  return todas
    .filter((c) => c.reemplazadaPor == null)
    .map((compra) => ({ compra, numero: numeroDeRaiz(compra, porId) }))
    .sort((a, b) => b.compra.fecha.localeCompare(a.compra.fecha) || b.compra.id - a.compra.id)
}

export type EstadoFiltro = 'vigentes' | 'anuladas' | 'todas'

export type FiltrosCompras = {
  q: string
  desde: string
  hasta: string
  estado: EstadoFiltro
}

export function filtrarCompras(lista: CompraVista[], filtros: FiltrosCompras): CompraVista[] {
  const texto = normalizar(filtros.q)
  return lista.filter(({ compra }) => {
    if (filtros.estado === 'vigentes' && compra.anulada) return false
    if (filtros.estado === 'anuladas' && !compra.anulada) return false
    if (filtros.desde && compra.fecha < filtros.desde) return false
    if (filtros.hasta && compra.fecha > filtros.hasta) return false
    if (!texto) return true
    return (
      normalizar(compra.proveedor ?? '').includes(texto) ||
      compra.items.some((item) => normalizar(item.insumoNombre).includes(texto))
    )
  })
}

/** "Harina, Queso +1" */
export function resumenItems(compra: Compra, mostrar = 2): string {
  const nombres = compra.items.map((i) => i.insumoNombre)
  const primeros = nombres.slice(0, mostrar).join(', ')
  return nombres.length > mostrar ? `${primeros} +${nombres.length - mostrar}` : primeros
}

// ---- Metrics: everything is computed from the purchases already loaded ----

const mesDe = (fecha: string) => fecha.slice(0, 7) // "2026-11"

function mesAnterior(clave: string): string {
  const [anio, mes] = clave.split('-').map(Number)
  return mes === 1 ? `${anio - 1}-12` : `${anio}-${String(mes - 1).padStart(2, '0')}`
}

/** The last `cantidad` month keys ("2026-06" … "2026-11"), oldest first, ending at `hasta`. */
export function ultimosMeses(hasta: string, cantidad: number): string[] {
  const meses = [hasta]
  while (meses.length < cantidad) meses.unshift(mesAnterior(meses[0]))
  return meses
}

export type GastoMensual = { mes: string; centavos: number; compras: number }

/** Total spent per month, counting only current, non-voided purchases. */
export function gastoPorMes(vigentes: Compra[], meses: string[]): GastoMensual[] {
  return meses.map((mes) => {
    const delMes = vigentes.filter((c) => mesDe(c.fecha) === mes)
    return { mes, centavos: delMes.reduce((s, c) => s + c.totalCentavos, 0), compras: delMes.length }
  })
}

export type ResumenCompras = {
  gastadoMes: number
  /** % change vs last month; null when last month has no spending to compare with. */
  variacion: number | null
  comprasMes: number
  proveedoresMes: number
  ultimaFecha: string | null
  ultima: Compra | null
}

export function resumenCompras(lista: CompraVista[], hoyMes: string): ResumenCompras {
  const vigentes = lista.map((v) => v.compra).filter((c) => !c.anulada)
  const delMes = vigentes.filter((c) => mesDe(c.fecha) === hoyMes)
  const anterior = vigentes.filter((c) => mesDe(c.fecha) === mesAnterior(hoyMes))

  const gastadoMes = delMes.reduce((s, c) => s + c.totalCentavos, 0)
  const gastadoAnterior = anterior.reduce((s, c) => s + c.totalCentavos, 0)
  const proveedores = new Set(delMes.map((c) => normalizar(c.proveedor ?? '')).filter(Boolean))
  // `lista` is sorted newest first, so the first current one is the latest.
  const ultima = vigentes[0] ?? null

  return {
    gastadoMes,
    variacion: gastadoAnterior > 0 ? ((gastadoMes - gastadoAnterior) / gastadoAnterior) * 100 : null,
    comprasMes: delMes.length,
    proveedoresMes: proveedores.size,
    ultimaFecha: ultima?.fecha ?? null,
    ultima,
  }
}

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
