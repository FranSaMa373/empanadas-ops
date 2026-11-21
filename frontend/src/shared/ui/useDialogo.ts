import { createContext, useContext } from 'react'

export type ControlDialogo = {
  /** Call from change handlers: the form now has unsaved changes. */
  marcarSucio: () => void
  /** Nothing unsaved any more (a screen that saves and stays open for the next one). */
  marcarLimpio: () => void
  /** Whether anything was changed since the dialog opened (an edit form with no changes can skip saving). */
  estaSucio: () => boolean
  /** Ask to close: confirms first if there are unsaved changes. */
  solicitarCierre: () => void
  /** Close now, no questions (after saving). */
  cerrar: () => void
  /** Before leaving through a link: true if there is nothing unsaved or the person agrees to discard it. */
  puedeSalir: () => boolean
}

export const DialogoContexto = createContext<ControlDialogo | null>(null)

export function useDialogo(): ControlDialogo {
  const control = useContext(DialogoContexto)
  if (!control) throw new Error('useDialogo must be used inside <Dialog>')
  return control
}
