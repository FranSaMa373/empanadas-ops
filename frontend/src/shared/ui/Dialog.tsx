import { useEffect, useId, useMemo, useRef } from 'react'
import type { ReactNode } from 'react'
import { cn } from '../lib/cn'
import { Button } from './Button'
import { IconoCerrar } from './icons'
import { DialogoContexto } from './useDialogo'
import type { ControlDialogo } from './useDialogo'

type Props = {
  titulo: string
  descripcion?: string
  /** Closes the dialog (navigates back to the list). */
  onCerrar: () => void
  /**
   * 'xl': near the full viewport (min(1366px, 100vw − 1rem) × 100dvh − 1rem) with a compact
   * header, for a screen that needs the whole width (the order screen, artboard 05).
   */
  ancho?: 'md' | 'lg' | 'xl'
  /**
   * false: no visible header; the title stays for screen readers and the content puts its own
   * close control (calling useDialogo().solicitarCierre), so the whole height is the content's.
   */
  cabecera?: boolean
  children: ReactNode
}

const MENSAJE_DESCARTAR = 'Hay cambios sin guardar. ¿Cerrar y descartarlos?'

/**
 * Modal dialog on the native <dialog> element: showModal() traps focus and
 * makes the rest of the page inert, Esc asks to close. Focus goes to the first
 * [data-autofocus] control and returns to whatever opened it. Full-screen
 * sheet on phones; on larger screens a centered panel whose body scrolls.
 */
export function Dialog({ titulo, descripcion, onCerrar, ancho = 'md', cabecera = true, children }: Props) {
  const ref = useRef<HTMLDialogElement>(null)
  const sucio = useRef(false)
  const idTitulo = useId()
  const idDescripcion = useId()

  useEffect(() => {
    const dialogo = ref.current
    if (!dialogo) return
    const quienAbrio = document.activeElement instanceof HTMLElement ? document.activeElement : null
    const overflowPrevio = document.body.style.overflow

    document.body.style.overflow = 'hidden'
    if (!dialogo.open) dialogo.showModal()
    dialogo.querySelector<HTMLElement>('[data-autofocus]')?.focus()

    return () => {
      document.body.style.overflow = overflowPrevio
      if (dialogo.open) dialogo.close()
      if (quienAbrio?.isConnected) quienAbrio.focus()
    }
  }, [])

  const control = useMemo<ControlDialogo>(
    () => ({
      marcarSucio: () => {
        sucio.current = true
      },
      marcarLimpio: () => {
        sucio.current = false
      },
      estaSucio: () => sucio.current,
      solicitarCierre: () => {
        if (!sucio.current || window.confirm(MENSAJE_DESCARTAR)) onCerrar()
      },
      cerrar: onCerrar,
      puedeSalir: () => !sucio.current || window.confirm(MENSAJE_DESCARTAR),
    }),
    [onCerrar],
  )

  return (
    <DialogoContexto.Provider value={control}>
      <dialog
        ref={ref}
        aria-labelledby={idTitulo}
        aria-describedby={descripcion ? idDescripcion : undefined}
        onCancel={(event) => {
          // Esc: do not let the browser close it; go through the unsaved-changes check.
          event.preventDefault()
          control.solicitarCierre()
        }}
        className={cn(
          'm-auto w-full overflow-hidden bg-panel p-0 text-ink shadow-dialog backdrop:bg-ink/50',
          'open:flex open:animate-aparecer open:flex-col',
          'max-sm:m-0 max-sm:h-dvh max-sm:max-h-none max-sm:max-w-none',
          'sm:rounded-panel',
          ancho === 'xl'
            ? 'sm:h-[calc(100dvh-1rem)] sm:max-h-[calc(100dvh-1rem)] sm:max-w-[min(1366px,calc(100vw-1rem))]'
            : ancho === 'lg'
              ? 'sm:max-h-[calc(100dvh-3rem)] sm:max-w-3xl'
              : 'sm:max-h-[calc(100dvh-3rem)] sm:max-w-lg',
        )}
      >
        {cabecera ? (
          <header
            className={cn(
              'flex items-start justify-between gap-3 border-b border-line px-4 sm:px-6',
              ancho === 'xl' ? 'py-1.5' : 'py-3.5 sm:py-4',
            )}
          >
            <div className="min-w-0">
              <h2 id={idTitulo} className={cn('font-semibold tracking-tight', ancho === 'xl' ? 'text-lg' : 'text-xl', 'pt-2.5')}>
                {titulo}
              </h2>
              {descripcion && (
                <p id={idDescripcion} className="mt-0.5 text-sm text-soft">
                  {descripcion}
                </p>
              )}
            </div>
            {/* The universal X alone (S11 of pedidos.md): no visible label, its name is the aria-label. */}
            <Button
              variant="ghost"
              icono
              aria-label="Cerrar"
              title="Cerrar"
              className="-mr-2 shrink-0"
              onClick={control.solicitarCierre}
            >
              <IconoCerrar className="size-4.5" />
            </Button>
          </header>
        ) : (
          <div className="sr-only">
            <h2 id={idTitulo}>{titulo}</h2>
            {descripcion && <p id={idDescripcion}>{descripcion}</p>}
          </div>
        )}
        {children}
      </dialog>
    </DialogoContexto.Provider>
  )
}

/** Scrollable middle of a dialog. */
export function CuerpoDialog({ className, children }: { className?: string; children: ReactNode }) {
  return <div className={cn('min-h-0 flex-1 overflow-y-auto px-4 py-4 sm:px-6 sm:py-5', className)}>{children}</div>
}

/**
 * Fixed foot of a dialog: actions stay visible while the body scrolls.
 * On phones the children stack in reading order: the summary (a total) first, then the actions.
 */
export function PieDialog({ children }: { children: ReactNode }) {
  return (
    <footer className="flex flex-col gap-2.5 border-t border-line bg-panel px-4 py-3 sm:flex-row sm:items-center sm:justify-between sm:px-6">
      {children}
    </footer>
  )
}
