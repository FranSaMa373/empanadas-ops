import { createContext, useContext } from 'react'

export type ControlDialogo = {
  /** Call from change handlers: the form now has unsaved changes. */
  marcarSucio: () => void
  /** Ask to close: confirms first if there are unsaved changes. */
  solicitarCierre: () => void
  /** Close now, no questions (after saving). */
  cerrar: () => void
}

export const DialogoContexto = createContext<ControlDialogo | null>(null)

export function useDialogo(): ControlDialogo {
  const control = useContext(DialogoContexto)
  if (!control) throw new Error('useDialogo must be used inside <Dialog>')
  return control
}
