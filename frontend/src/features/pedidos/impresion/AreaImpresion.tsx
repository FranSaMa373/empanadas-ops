import { useSyncExternalStore } from 'react'
import { createPortal } from 'react-dom'
import { ComandaImpresa } from './ComandaImpresa'
import { comandaEnArea, suscribirImpresora } from './impresora'

/**
 * The print-only area, mounted once in the layout and portaled to <body> (outside #root), so
 * `@media print` can hide the whole app and print just this. Hidden on screen.
 */
export function AreaImpresion() {
  const comanda = useSyncExternalStore(suscribirImpresora, comandaEnArea, () => null)
  return createPortal(
    <div id="area-impresion" aria-hidden="true">
      {comanda && <ComandaImpresa comanda={comanda} />}
    </div>,
    document.body,
  )
}
