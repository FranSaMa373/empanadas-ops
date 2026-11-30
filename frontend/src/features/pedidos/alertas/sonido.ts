import { useSyncExternalStore } from 'react'
import { estaSilenciado } from './preferenciasSonido'

/**
 * The alert sounds (S3), made with Web Audio: no audio file to load or cache.
 *
 * Browsers keep audio off until the person touches the page once. The context is created on load
 * (where autoplay is allowed, a kiosk, it runs at once) and resumed on the first tap or key anywhere;
 * until then the top bar offers "Activar sonido" (useSonidoDesbloqueado).
 *
 * Every chime that actually plays dispatches `empanadas:sonido` on window with `{ motivo }`: the
 * Playwright checks listen to it (scripts/alertas-sonido.mjs), nothing in the app does.
 */
export type MotivoSonido = 'pedido-nuevo' | 'retiro-cerca' | 'pedido-por-confirmar'

/** What happened when asked to sound: it played, the device is muted, or audio is still blocked. */
export type ResultadoSonido = 'sono' | 'silenciado' | 'bloqueado'

export const EVENTO_SONIDO = 'empanadas:sonido'

type Nota = { frecuencia: number; inicio: number; duracion: number }

/** Two rising notes: something arrived. */
const NUEVO: Nota[] = [
  { frecuencia: 880, inicio: 0, duracion: 0.18 },
  { frecuencia: 1318.5, inicio: 0.14, duracion: 0.32 },
]
/** Three short even beeps: a pickup is close. */
const RETIRO: Nota[] = [
  { frecuencia: 784, inicio: 0, duracion: 0.12 },
  { frecuencia: 784, inicio: 0.2, duracion: 0.12 },
  { frecuencia: 784, inicio: 0.4, duracion: 0.2 },
]
/** Falling then rising: someone has to look at it (R3 bot orders). */
const POR_CONFIRMAR: Nota[] = [
  { frecuencia: 1046.5, inicio: 0, duracion: 0.16 },
  { frecuencia: 784, inicio: 0.16, duracion: 0.16 },
  { frecuencia: 1046.5, inicio: 0.32, duracion: 0.28 },
]
const MELODIAS: Record<MotivoSonido, Nota[]> = {
  'pedido-nuevo': NUEVO,
  'retiro-cerca': RETIRO,
  'pedido-por-confirmar': POR_CONFIRMAR,
}

let contexto: AudioContext | null = null
const oyentes = new Set<() => void>()

function avisar() {
  for (const oyente of oyentes) oyente()
}

function crear(): AudioContext | null {
  if (contexto) return contexto
  const Constructor =
    typeof window === 'undefined'
      ? undefined
      : (window.AudioContext ?? (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext)
  if (!Constructor) return null
  try {
    contexto = new Constructor()
  } catch {
    return null
  }
  contexto.addEventListener('statechange', avisar)
  return contexto
}

export function sonidoDesbloqueado(): boolean {
  return contexto?.state === 'running'
}

/** Resumes audio; must run inside a user gesture (a tap, a key) to work. */
export function activarSonido(): Promise<boolean> {
  const ctx = crear()
  if (!ctx) return Promise.resolve(false)
  if (ctx.state === 'running') return Promise.resolve(true)
  return ctx
    .resume()
    .then(() => {
      avisar()
      return sonidoDesbloqueado()
    })
    .catch(() => false)
}

let preparado = false

/** Once per page: the context, and the first gesture anywhere unlocks it. */
export function prepararSonido(): void {
  if (preparado || typeof window === 'undefined') return
  preparado = true
  crear()
  const alPrimerGesto = () => {
    void activarSonido().then((listo) => {
      if (!listo) return
      window.removeEventListener('pointerdown', alPrimerGesto, true)
      window.removeEventListener('keydown', alPrimerGesto, true)
    })
  }
  window.addEventListener('pointerdown', alPrimerGesto, true)
  window.addEventListener('keydown', alPrimerGesto, true)
}

function suscribir(oyente: () => void) {
  oyentes.add(oyente)
  return () => {
    oyentes.delete(oyente)
  }
}

export function useSonidoDesbloqueado(): boolean {
  return useSyncExternalStore(suscribir, sonidoDesbloqueado, () => false)
}

/** Plays the chime of `motivo`, unless this device is muted or audio is still blocked. */
export function sonar(motivo: MotivoSonido): ResultadoSonido {
  if (estaSilenciado()) return 'silenciado'
  const ctx = contexto
  if (!ctx || ctx.state !== 'running') return 'bloqueado'

  const ahora = ctx.currentTime + 0.02
  for (const nota of MELODIAS[motivo]) {
    const oscilador = ctx.createOscillator()
    const volumen = ctx.createGain()
    oscilador.type = 'sine'
    oscilador.frequency.value = nota.frecuencia
    const desde = ahora + nota.inicio
    const hasta = desde + nota.duracion
    // A soft attack and an exponential fade: a chime, not a click.
    volumen.gain.setValueAtTime(0.0001, desde)
    volumen.gain.exponentialRampToValueAtTime(0.3, desde + 0.015)
    volumen.gain.exponentialRampToValueAtTime(0.0001, hasta)
    oscilador.connect(volumen).connect(ctx.destination)
    oscilador.start(desde)
    oscilador.stop(hasta + 0.02)
  }
  window.dispatchEvent(new CustomEvent(EVENTO_SONIDO, { detail: { motivo } }))
  return 'sono'
}
