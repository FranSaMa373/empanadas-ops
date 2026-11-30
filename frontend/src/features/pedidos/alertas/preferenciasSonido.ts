import { useSyncExternalStore } from 'react'

/**
 * Sound preferences of this device (S3), in localStorage: no backend, every counter decides its own.
 * - muted: "el sonido que se pueda silenciar", remembered on this device;
 * - reminder minutes: how long before `retiraA` an order still Pendiente or En preparación sounds.
 */
const CLAVE_SILENCIO = 'empanadas-ops:sonido-silenciado'
const CLAVE_MINUTOS = 'empanadas-ops:recordatorio-minutos'

export const MINUTOS_RECORDATORIO_POR_DEFECTO = 15
export const MINUTOS_RECORDATORIO_MIN = 5
export const MINUTOS_RECORDATORIO_MAX = 60

const oyentes = new Set<() => void>()

function avisar() {
  for (const oyente of oyentes) oyente()
}

function suscribir(oyente: () => void) {
  oyentes.add(oyente)
  // Another tab of this device changed it.
  window.addEventListener('storage', oyente)
  return () => {
    oyentes.delete(oyente)
    window.removeEventListener('storage', oyente)
  }
}

function leer(clave: string): string | null {
  try {
    return localStorage.getItem(clave)
  } catch {
    return null
  }
}

function escribir(clave: string, valor: string) {
  try {
    localStorage.setItem(clave, valor)
  } catch {
    // Private mode: the choice lasts this visit only (the store below still has it).
  }
}

let silencioEnMemoria: boolean | null = null
let minutosEnMemoria: number | null = null

export function estaSilenciado(): boolean {
  const guardado = leer(CLAVE_SILENCIO)
  return guardado === null ? silencioEnMemoria === true : guardado === '1'
}

export function silenciar(silenciado: boolean) {
  silencioEnMemoria = silenciado
  escribir(CLAVE_SILENCIO, silenciado ? '1' : '0')
  avisar()
}

export function useSilenciado(): boolean {
  return useSyncExternalStore(suscribir, estaSilenciado, () => false)
}

/** Whole minutes between MIN and MAX, or null. */
export function minutosValidos(valor: unknown): number | null {
  const n = typeof valor === 'number' ? valor : Number(valor)
  if (!Number.isInteger(n) || n < MINUTOS_RECORDATORIO_MIN || n > MINUTOS_RECORDATORIO_MAX) return null
  return n
}

export function minutosRecordatorio(): number {
  const guardado = leer(CLAVE_MINUTOS)
  return minutosValidos(guardado === null ? NaN : guardado) ?? minutosEnMemoria ?? MINUTOS_RECORDATORIO_POR_DEFECTO
}

/** Out of range is ignored: the field shows the error and nothing changes. */
export function guardarMinutosRecordatorio(minutos: number): boolean {
  const valido = minutosValidos(minutos)
  if (valido === null) return false
  minutosEnMemoria = valido
  escribir(CLAVE_MINUTOS, String(valido))
  avisar()
  return true
}

export function useMinutosRecordatorio(): number {
  return useSyncExternalStore(suscribir, minutosRecordatorio, () => MINUTOS_RECORDATORIO_POR_DEFECTO)
}
