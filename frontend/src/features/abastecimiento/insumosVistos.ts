import { useEffect, useState } from 'react'
import type { Insumo } from './abastecimientoApi'

const CLAVE = 'empanadas-ops.insumos.costoVistoEn'

function leer(): number | null {
  try {
    const guardado = window.localStorage.getItem(CLAVE)
    const valor = guardado == null ? NaN : Number(guardado)
    return Number.isFinite(valor) ? valor : null
  } catch {
    return null
  }
}

/**
 * Which supplies changed cost since the owner last looked at the list.
 *
 * What is remembered is the newest `costoActualizadoEn` the owner has seen (a
 * server instant), not the device clock, so a wrong tablet clock cannot hide
 * or invent changes. The baseline is read once when the screen opens: the
 * highlight stays for the whole visit and is gone on the next one.
 * On the very first visit there is nothing to compare with, so nothing lights up.
 */
export function useCostosNuevos(insumos: Insumo[] | undefined): Set<number> {
  const [visto] = useState(leer)

  const nuevos = new Set<number>()
  let masReciente = 0
  for (const insumo of insumos ?? []) {
    if (!insumo.costoActualizadoEn) continue
    const instante = Date.parse(insumo.costoActualizadoEn)
    if (Number.isNaN(instante)) continue
    masReciente = Math.max(masReciente, instante)
    if (visto != null && instante > visto) nuevos.add(insumo.id)
  }

  useEffect(() => {
    if (masReciente === 0) return
    try {
      const guardado = leer()
      if (guardado == null || masReciente > guardado) window.localStorage.setItem(CLAVE, String(masReciente))
    } catch {
      // Private mode or storage full: the highlight is a courtesy, not a requirement.
    }
  }, [masReciente])

  return nuevos
}
