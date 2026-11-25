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
              'flex items-start justify-between gap-3 border-b border-line px-4 sm:px-5',
              ancho === 'xl' ? 'py-1.5' : 'py-2.5',
            )}
          >
            <div className="min-w-0">
              <h2 id={idTitulo} className={cn('text-lg font-semibold tracking-tight', 'pt-1.5 pointer-coarse:pt-2.5')}>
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
              <IconoCerrar className="size-4" />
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
  return <div className={cn('min-h-0 flex-1 overflow-y-auto px-4 py-3.5 sm:px-5 sm:py-4', className)}>{children}</div>
}

/**
 * Fixed foot of a dialog: actions stay visible while the body scrolls.
 * Two children, the same in every dialog: on the left a summary (a <TotalDialog>, or an empty
 * <span /> when there is none), on the right the <AccionesDialog>. On phones they stack in
 * reading order: the summary first, then the actions.
 */
export function PieDialog({ children }: { children: ReactNode }) {
  return (
    <footer className="flex flex-col gap-2 border-t border-line bg-panel px-4 py-2.5 sm:flex-row sm:items-center sm:justify-between sm:px-5">
      {children}
    </footer>
  )
}

/**
 * The foot's actions: the secondary one (Cancelar, Cerrar, Volver) first, then the one primary.
 * Stacked on phones with the primary on top, where the thumb reaches it.
 */
export function AccionesDialog({ children }: { children: ReactNode }) {
  return <div className="flex flex-col-reverse gap-2 sm:flex-row sm:items-center">{children}</div>
}

/** The foot of a dialog with nothing to do but read (a failed load, a missing record): Cerrar alone. */
export function PieCerrar({ onCerrar }: { onCerrar: () => void }) {
  return (
    <PieDialog>
      <span />
      <AccionesDialog>
        <Button variant="secondary" onClick={onCerrar}>
          Cerrar
        </Button>
      </AccionesDialog>
    </PieDialog>
  )
}

/** A body with nothing to act on (a load error, an empty state) and the Cerrar foot. */
export function SoloCerrar({ onCerrar, children }: { onCerrar: () => void; children: ReactNode }) {
  return (
    <>
      <CuerpoDialog>{children}</CuerpoDialog>
      <PieCerrar onCerrar={onCerrar} />
    </>
  )
}

/** The figure that sums up a dialog (a total, a cost), at the left of its foot: a quiet label and the amount. */
export function TotalDialog({ etiqueta, children }: { etiqueta: string; children: ReactNode }) {
  return (
    <p className="flex items-baseline gap-2 text-sm text-soft">
      {etiqueta}
      <span className="dinero text-xl font-semibold tracking-tight text-ink">{children}</span>
    </p>
  )
}

/** A detail's facts as quiet label/value pairs on the panel itself (no box): two columns, three from 640px. */
export function Datos({ className, children }: { className?: string; children: ReactNode }) {
  return <dl className={cn('grid grid-cols-2 gap-x-6 gap-y-3 sm:grid-cols-3', className)}>{children}</dl>
}

export function Dato({ etiqueta, children }: { etiqueta: string; children: ReactNode }) {
  return (
    <div className="min-w-0">
      <dt className="text-xs font-medium text-soft">{etiqueta}</dt>
      <dd className="mt-0.5 break-words">{children}</dd>
    </div>
  )
}

/** The small heading over a part of a dialog's body ("Ítems", "Montos"), with room for its row actions on the right. */
export function TituloSeccion({ id, children, acciones }: { id?: string; children: ReactNode; acciones?: ReactNode }) {
  return (
    <div className={cn('mb-1.5 flex items-center justify-between gap-3', acciones && 'min-h-9 pointer-coarse:min-h-11')}>
      <h3 id={id} className="text-sm font-semibold">
        {children}
      </h3>
      {acciones}
    </div>
  )
}
