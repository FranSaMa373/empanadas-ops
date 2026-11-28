import { useEffect } from 'react'

const PIXELES_POR_LINEA = 16

/** Whether the wheel is over a column list that can still scroll that way itself. */
function columnaLoUsa(objetivo: EventTarget | null, fila: HTMLElement, delta: number): boolean {
  let el = objetivo instanceof Element ? objetivo : null
  while (el && el !== fila) {
    if (el instanceof HTMLElement && el.scrollHeight > el.clientHeight + 1) {
      const estilo = getComputedStyle(el).overflowY
      if (estilo === 'auto' || estilo === 'scroll') {
        const max = el.scrollHeight - el.clientHeight
        if ((delta > 0 && el.scrollTop < max - 1) || (delta < 0 && el.scrollTop > 0)) return true
      }
    }
    el = el.parentElement
  }
  return false
}

/**
 * Lets a mouse wheel scroll the Pedidos board sideways when it is wider than the screen (S13, L18):
 * a vertical wheel over a column scrolls that column first; over a column head, or once the column
 * is at its end, it moves the board left and right. Shift+wheel and touchpads (horizontal deltas)
 * keep the browser's own scrolling. Does nothing when the board does not overflow (it fits, or the
 * columns stack on phones) or is already at its end, so the page scrolls as usual there.
 *
 * @param fila the board element (from a callback ref: it mounts after the list loads)
 */
export function useRuedaHorizontal(fila: HTMLElement | null) {
  useEffect(() => {
    if (!fila) return
    function onWheel(e: WheelEvent) {
      if (!fila || e.shiftKey || e.ctrlKey || Math.abs(e.deltaX) >= Math.abs(e.deltaY)) return
      const max = fila.scrollWidth - fila.clientWidth
      if (max <= 0) return
      const delta = e.deltaMode === WheelEvent.DOM_DELTA_LINE ? e.deltaY * PIXELES_POR_LINEA : e.deltaY
      if (columnaLoUsa(e.target, fila, delta)) return
      if ((delta < 0 && fila.scrollLeft <= 0) || (delta > 0 && fila.scrollLeft >= max - 1)) return
      e.preventDefault()
      fila.scrollLeft += delta
    }
    // Not passive: it has to stop the page from scrolling down while the board moves sideways.
    fila.addEventListener('wheel', onWheel, { passive: false })
    return () => fila.removeEventListener('wheel', onWheel)
  }, [fila])
}
