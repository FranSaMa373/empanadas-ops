import { useQueryClient } from '@tanstack/react-query'
import { useCallback, useEffect, useRef, useState } from 'react'
import { clavesPedidos, useColaImpresionQuery } from '../queries'
import type { Pedido } from '../pedidosApi'
import {
  confirmarPendientes,
  imprimirComanda,
  puedeImprimirDeLaCola,
  suscribirRechazos,
  type ResultadoImpresion,
} from './impresora'

/**
 * Auto-print (S6): while a screen with this hook is open, the print queue (today's TOMADO orders)
 * is polled every ~5 s and each pending comanda is printed and marked, one by one. Orders taken on
 * the order screen print right away; the queue catches the rest (future channels, a failed print,
 * another tab). An order is never printed twice in the session (see impresora.ts); for printing
 * without a dialog see the `--kiosk-printing` note there.
 *
 * Comandas printed for an order that was no longer printable (409/404 when marking it) come back
 * in `rechazos`, one notice each, until `descartarRechazos` (show them with <AvisosRechazo />).
 *
 * @param alImprimir called after each comanda the queue printed, to show its stock warnings
 */
export function useColaImpresion(alImprimir?: (resultado: ResultadoImpresion) => void, activa = true) {
  const cola = useColaImpresionQuery(activa)
  const queryClient = useQueryClient()
  const aviso = useRef(alImprimir)
  const [rechazos, setRechazos] = useState<string[]>([])
  useEffect(() => suscribirRechazos((texto) => setRechazos((previos) => [...previos, texto])), [])
  const descartarRechazos = useCallback(() => setRechazos([]), [])
  useEffect(() => {
    aviso.current = alImprimir
  })

  useEffect(() => {
    if (!activa || !cola.data) return
    let hubo = false
    const trabajos: Promise<unknown>[] = []
    for (const comanda of cola.data) {
      if (!puedeImprimirDeLaCola(comanda.pedido.id)) continue
      hubo = true
      trabajos.push(imprimirComanda(comanda).then((r) => aviso.current?.(r)))
    }
    trabajos.push(
      confirmarPendientes().then((confirmados: Pedido[]) => {
        if (confirmados.length > 0) hubo = true
      }),
    )
    void Promise.all(trabajos).then(() => {
      if (!hubo) return
      // Printing moved orders and stock.
      void queryClient.invalidateQueries({ queryKey: clavesPedidos.todos })
      void queryClient.invalidateQueries({ queryKey: ['stock'] })
      void queryClient.invalidateQueries({ queryKey: ['productos'] })
    })
  }, [activa, cola.data, queryClient])

  return { pendientes: cola.data?.length ?? 0, error: cola.error, rechazos, descartarRechazos }
}
