import { createContext, useCallback, useContext, useEffect, useRef, useState, type PointerEvent } from 'react'
import type { PedidoVista } from './comandasApi'
import { columnaDe, type ColumnaTablero } from './tableroVista'

/** A card being dragged: where it comes from and the column under the pointer. */
export type Arrastre = {
  pedido: PedidoVista
  origen: ColumnaTablero
  sobre: ColumnaTablero | null
  /** Size and first position of the floating copy. */
  ancho: number
  x: number
  y: number
}

/** Starts a possible drag from a card's header; a tap without moving stays a tap (it toggles the card). */
export type IniciarArrastre = (e: PointerEvent<HTMLElement>, pedido: PedidoVista, tarjeta: HTMLElement) => void

export const ContextoArrastre = createContext<IniciarArrastre | null>(null)

export function useIniciarArrastre(): IniciarArrastre | null {
  return useContext(ContextoArrastre)
}

/** Mouse: the drag starts after this many pixels. Touch: a move before the long press is a scroll. */
const UMBRAL_PX = 6
const PRESION_LARGA_MS = 280
const BORDE_AUTOSCROLL_PX = 56

function columnaEn(x: number, y: number): ColumnaTablero | null {
  const el = document.elementFromPoint(x, y)?.closest<HTMLElement>('[data-columna]')
  return (el?.dataset.columna as ColumnaTablero | undefined) ?? null
}

/** Swallows the click that follows a drag, so dropping a card does not also expand it. */
function tragarProximoClick() {
  const tragar = (e: MouseEvent) => {
    e.preventDefault()
    e.stopPropagation()
  }
  window.addEventListener('click', tragar, { capture: true, once: true })
  setTimeout(() => window.removeEventListener('click', tragar, { capture: true }), 0)
}

/**
 * Pointer-based drag of the board's cards (mouse, pen and touch). With a mouse it starts once the
 * pointer moves a few pixels; on touch after a long press, so a normal swipe still scrolls the
 * column. While dragging, a floating copy follows the pointer (the `fantasma` ref) and `arrastre`
 * says which column is under it; the board scrolls sideways near its edges. Escape cancels.
 *
 * @param tablero the board element, for edge auto-scroll
 * @param onSoltar called when a card is released over a column other than its own
 */
export function useArrastrePedido(
  tablero: HTMLElement | null,
  onSoltar: (pedido: PedidoVista, origen: ColumnaTablero, destino: ColumnaTablero) => void,
) {
  const [arrastre, setArrastre] = useState<Arrastre | null>(null)
  const fantasma = useRef<HTMLDivElement | null>(null)
  const terminarActual = useRef<(() => void) | null>(null)
  const soltarRef = useRef(onSoltar)
  const tableroRef = useRef(tablero)
  useEffect(() => {
    soltarRef.current = onSoltar
    tableroRef.current = tablero
  })
  // Unmounting mid-drag removes the window listeners.
  useEffect(() => () => terminarActual.current?.(), [])

  const iniciar = useCallback<IniciarArrastre>((e, pedido, tarjeta) => {
    if (e.pointerType === 'mouse' && e.button !== 0) return
    terminarActual.current?.()
    const pointerId = e.pointerId
    const tactil = e.pointerType !== 'mouse'
    const inicioX = e.clientX
    const inicioY = e.clientY
    const rect = tarjeta.getBoundingClientRect()
    const desfaseX = inicioX - rect.left
    const desfaseY = inicioY - rect.top
    const origen = columnaDe(pedido.estado)
    let ultimoX = inicioX
    let ultimoY = inicioY
    let activo = false
    let sobre: ColumnaTablero | null = null
    let temporizador: ReturnType<typeof setTimeout> | undefined

    function activar() {
      activo = true
      sobre = origen
      setArrastre({ pedido, origen, sobre, ancho: rect.width, x: ultimoX - desfaseX, y: ultimoY - desfaseY })
      if (tactil) navigator.vibrate?.(12)
    }

    function mover(ev: globalThis.PointerEvent) {
      if (ev.pointerId !== pointerId) return
      ultimoX = ev.clientX
      ultimoY = ev.clientY
      if (!activo) {
        const distancia = Math.hypot(ev.clientX - inicioX, ev.clientY - inicioY)
        if (distancia < UMBRAL_PX) return
        if (tactil) return terminar() // moved before the long press: the user is scrolling
        activar()
      }
      if (fantasma.current) {
        fantasma.current.style.transform = `translate(${ev.clientX - desfaseX}px, ${ev.clientY - desfaseY}px)`
      }
      const col = columnaEn(ev.clientX, ev.clientY)
      if (col !== sobre) {
        sobre = col
        setArrastre((a) => (a ? { ...a, sobre: col } : a))
      }
      const fila = tableroRef.current
      if (fila && fila.scrollWidth > fila.clientWidth) {
        const r = fila.getBoundingClientRect()
        if (ev.clientX < r.left + BORDE_AUTOSCROLL_PX) fila.scrollLeft -= 14
        else if (ev.clientX > r.right - BORDE_AUTOSCROLL_PX) fila.scrollLeft += 14
      }
    }

    function soltar(ev: globalThis.PointerEvent) {
      if (ev.pointerId !== pointerId) return
      const destino = activo ? columnaEn(ev.clientX, ev.clientY) : null
      if (activo) tragarProximoClick()
      terminar()
      if (destino && destino !== origen) soltarRef.current(pedido, origen, destino)
    }

    function cancelar(ev: globalThis.PointerEvent) {
      if (ev.pointerId === pointerId) terminar()
    }

    function tecla(ev: KeyboardEvent) {
      if (ev.key === 'Escape' && activo) {
        ev.preventDefault()
        // The button is still held: swallow the click of the release that follows, not one now.
        const alSoltar = (up: globalThis.PointerEvent) => {
          if (up.pointerId !== pointerId) return
          window.removeEventListener('pointerup', alSoltar, { capture: true })
          tragarProximoClick()
        }
        window.addEventListener('pointerup', alSoltar, { capture: true })
        terminar()
      }
    }

    // Once dragging on touch, the finger must move the card, not scroll the page.
    function bloquearScroll(ev: TouchEvent) {
      if (activo) ev.preventDefault()
    }

    function terminar() {
      clearTimeout(temporizador)
      window.removeEventListener('pointermove', mover)
      window.removeEventListener('pointerup', soltar)
      window.removeEventListener('pointercancel', cancelar)
      window.removeEventListener('keydown', tecla)
      window.removeEventListener('touchmove', bloquearScroll)
      terminarActual.current = null
      if (activo) setArrastre(null)
      activo = false
    }

    window.addEventListener('pointermove', mover)
    window.addEventListener('pointerup', soltar)
    window.addEventListener('pointercancel', cancelar)
    window.addEventListener('keydown', tecla)
    window.addEventListener('touchmove', bloquearScroll, { passive: false })
    terminarActual.current = terminar
    if (tactil) temporizador = setTimeout(activar, PRESION_LARGA_MS)
  }, [])

  return { arrastre, iniciar, fantasma }
}
