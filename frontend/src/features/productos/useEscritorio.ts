import { useSyncExternalStore } from 'react'

/** The same breakpoint as the shell's fixed sidebar: from 1024px the detail is a side panel. */
const CONSULTA_ESCRITORIO = '(min-width: 1024px)'

function suscribir(avisar: () => void) {
  const media = window.matchMedia(CONSULTA_ESCRITORIO)
  media.addEventListener('change', avisar)
  return () => media.removeEventListener('change', avisar)
}

const esEscritorio = () => window.matchMedia(CONSULTA_ESCRITORIO).matches

/** True from 1024px up: the products list shows the selected product beside it instead of in a dialog. */
export function useEscritorio(): boolean {
  return useSyncExternalStore(suscribir, esEscritorio, () => true)
}
