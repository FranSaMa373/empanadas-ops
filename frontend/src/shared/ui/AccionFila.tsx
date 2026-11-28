import type { ComponentProps, ReactNode } from 'react'
import { cn } from '../lib/cn'
import { Button, ButtonLink } from './Button'
import { Tooltip } from './Tooltip'

/*
 * The one row-action style of the app (direction B, the Insumos pattern): quiet icon-only
 * buttons, borderless with a Wash fill on hover, 36px with a mouse and 44px on coarse pointers,
 * a visible tooltip with the short verb and an accessible name that names the row. The
 * destructive one goes last with a red icon. Order: view, edit, other, destructive.
 */

type AccionBase = {
  /** The visible hint (short: "Editar"). */
  pista: string
  /** The accessible name, naming the row ("Editar insumo Harina"). */
  nombre: string
  icono: ReactNode
  /** Destructive (desactivar, anular, quitar): red icon. */
  peligro?: boolean
  /** Where the tooltip lines up (see Tooltip); 'fin' for actions at the end of a line in a form. */
  alinear?: ComponentProps<typeof Tooltip>['alinear']
}

const claseIcono = (peligro: boolean) =>
  cn('inline-flex', peligro ? 'text-danger' : 'text-soft transition-colors duration-150 group-hover:text-ink')

/** A quiet icon-only row action (borderless, wash on hover) with its tooltip. */
export function AccionFila({
  pista,
  nombre,
  icono,
  peligro = false,
  alinear,
  className,
  ...props
}: AccionBase & Omit<ComponentProps<typeof Button>, 'children' | 'variant' | 'icono'>) {
  return (
    <Tooltip texto={pista} alinear={alinear}>
      <Button variant="ghost" icono aria-label={nombre} className={cn('group', className)} {...props}>
        <span className={claseIcono(peligro)}>{icono}</span>
      </Button>
    </Tooltip>
  )
}

/** The same, as a link (to a dialog route). */
export function AccionFilaLink({
  pista,
  nombre,
  icono,
  peligro = false,
  alinear,
  className,
  ...props
}: AccionBase & Omit<ComponentProps<typeof ButtonLink>, 'children' | 'variant' | 'icono'>) {
  return (
    <Tooltip texto={pista} alinear={alinear}>
      <ButtonLink variant="ghost" icono aria-label={nombre} className={cn('group', className)} {...props}>
        <span className={claseIcono(peligro)}>{icono}</span>
      </ButtonLink>
    </Tooltip>
  )
}

/**
 * The row's group of actions: tight, right-aligned in a table cell from 640px; on phones it
 * starts at the card's left edge (the negative margin lines the first icon up with the text).
 */
export function AccionesFila({ children, className }: { children: ReactNode; className?: string }) {
  return <div className={cn('-ml-2.5 flex gap-0.5 sm:-mr-2 sm:ml-0 sm:justify-end', className)}>{children}</div>
}
