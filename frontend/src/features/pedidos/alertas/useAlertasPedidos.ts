import { useQuery } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { idDePestania } from '../../../api/origen'
import { useEnLinea } from '../../../app/useConexion'
import { clavesComandas } from '../comandas/queries'
import { listarPedidosDeLaNoche, type PedidoVista } from '../comandas/comandasApi'
import { suscribirEventosPedido, useStreamSano } from '../enVivo/tableroEnVivo'
import { useMinutosRecordatorio } from './preferenciasSonido'
import { prepararSonido, sonar, useSonidoDesbloqueado, type ResultadoSonido } from './sonido'

/**
 * Sound alerts of the whole app (S3), mounted once in the shell:
 * - "Entra un pedido nuevo": a live TOMADO event whose `origen` is not this tab (an order taken
 *   here does not sound here). Only live events sound: saved or refetched data never does.
 * - "Se acerca la hora de retiro": an order still Pendiente or En preparación whose `retiraA` is
 *   less than N minutes away (Configuración › Pedidos, 15 by default), once per order and day on
 *   this device, so a reload does not repeat it. Only with data fetched online in this page: a copy
 *   restored offline (S4) never sounds. An order taken already inside its window (pickup in 10 min,
 *   N = 15) does not get the reminder: whoever took it knows.
 * - "Uno pendiente que hay que confirmar" (R3 bot orders): avisarPedidoPorConfirmar, ready and
 *   unused until those orders exist.
 */
const REVISION_MS = 15_000
/** Without the live stream, the orders this hook reads are polled at this pace. */
const REFRESCO_SIN_STREAM_MS = 60_000
const CLAVE_AVISADOS = 'empanadas-ops:recordatorios-retiro'

const ESPERAN_RETIRO = new Set<PedidoVista['estado']>(['TOMADO', 'EN_PREPARACION'])

/** R3 hook: a bot order waiting for someone to confirm it. Nothing calls it yet. */
export function avisarPedidoPorConfirmar(): ResultadoSonido {
  return sonar('pedido-por-confirmar')
}

function diaLocal(ms: number): string {
  const d = new Date(ms)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

/** Ids already reminded today on this device; another day starts empty. */
function leerAvisados(hoy: string): Set<number> {
  try {
    const guardado = JSON.parse(localStorage.getItem(CLAVE_AVISADOS) ?? 'null') as { dia?: string; ids?: unknown } | null
    if (guardado?.dia === hoy && Array.isArray(guardado.ids)) return new Set(guardado.ids.filter((id) => typeof id === 'number'))
  } catch {
    // Unreadable: start over.
  }
  return new Set()
}

function guardarAvisados(hoy: string, ids: Set<number>) {
  try {
    localStorage.setItem(CLAVE_AVISADOS, JSON.stringify({ dia: hoy, ids: [...ids] }))
  } catch {
    // Private mode: a reload may remind again.
  }
}

/** Local "yyyy-MM-dd" + "HH:mm[:ss]" (the shop's time, as the backend sends it) to ms. */
function instante(fecha: string, hora: string): number {
  return new Date(`${fecha}T${hora.length === 5 ? `${hora}:00` : hora}`).getTime()
}

/** The orders whose reminder is due now and was not given yet. */
export function recordatoriosDebidos(pedidos: readonly PedidoVista[], ahora: number, minutos: number, avisados: Set<number>): PedidoVista[] {
  const anticipo = minutos * 60_000
  return pedidos.filter((p) => {
    if (!p.retiraA || !ESPERAN_RETIRO.has(p.estado) || avisados.has(p.id)) return false
    const retiro = instante(p.fecha, p.retiraA)
    const aviso = retiro - anticipo
    if (Number.isNaN(retiro) || ahora < aviso || ahora >= retiro) return false
    const creado = new Date(p.creadoEn).getTime()
    return Number.isNaN(creado) || creado < aviso
  })
}

export function useAlertasPedidos(): void {
  const enLinea = useEnLinea()
  const streamSano = useStreamSano()
  const minutos = useMinutosRecordatorio()
  // Unlocking audio re-checks at once: reminders that were waiting for it sound then.
  const desbloqueado = useSonidoDesbloqueado()
  // The board's own query: the live stream refetches it on every change, so it polls only without it.
  const pedidos = useQuery({
    queryKey: clavesComandas.noche,
    queryFn: listarPedidosDeLaNoche,
    staleTime: 0,
    refetchInterval: streamSano ? false : REFRESCO_SIN_STREAM_MS,
  })
  const [ahora, setAhora] = useState(() => Date.now())

  useEffect(() => {
    prepararSonido()
    const yo = idDePestania()
    return suscribirEventosPedido((evento) => {
      if (evento.tipo === 'TOMADO' && evento.origen !== yo) sonar('pedido-nuevo')
    })
  }, [])

  useEffect(() => {
    const reloj = setInterval(() => setAhora(Date.now()), REVISION_MS)
    return () => clearInterval(reloj)
  }, [])

  const lista = pedidos.data
  const frescos = enLinea && pedidos.isFetchedAfterMount && !pedidos.isError
  useEffect(() => {
    if (!frescos || !lista || !desbloqueado) return
    const hoy = diaLocal(ahora)
    const avisados = leerAvisados(hoy)
    const debidos = recordatoriosDebidos(lista, ahora, minutos, avisados)
    if (debidos.length === 0) return
    // Several due together: one chime. Blocked audio keeps them pending until it is unlocked.
    if (sonar('retiro-cerca') === 'bloqueado') return
    for (const p of debidos) avisados.add(p.id)
    guardarAvisados(hoy, avisados)
  }, [frescos, lista, ahora, minutos, desbloqueado])
}
