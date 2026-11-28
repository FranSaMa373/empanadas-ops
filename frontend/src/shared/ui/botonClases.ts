import { cn } from '../lib/cn'

export type Variant = 'primary' | 'secondary' | 'ghost' | 'danger' | 'danger-quiet' | 'rail'

/*
 * Direction B ("Panel claro, acento bordo"): Bordo is reserved for the one primary action;
 * everything else is a quiet cream control with a Line Strong border (3.6:1 on panel) or a
 * borderless ghost that fills with Wash on hover.
 */
const variants: Record<Variant, string> = {
  primary: 'bg-bordo text-white hover:bg-bordo-strong active:bg-bordo-strong',
  secondary: 'border border-line-strong bg-panel text-ink hover:bg-wash active:bg-wash',
  ghost: 'text-ink hover:bg-wash active:bg-wash',
  danger: 'border border-danger bg-panel text-danger hover:bg-danger-wash active:bg-danger-wash',
  // A quiet row action: neutral border, danger ink (always with its icon and an accessible name).
  'danger-quiet':
    'border border-line-strong bg-panel text-danger hover:border-danger hover:bg-danger-wash active:bg-danger-wash',
  // On a dark Bordo surface (kept for the shell; the light sidebar no longer needs it).
  rail: 'border border-rail-line text-rail-ink hover:bg-white/10 active:bg-white/10',
}

/**
 * One class string for buttons and for links that look like buttons.
 * 36px with a mouse, 44px touch targets on coarse pointers (phones, tablets); `icono` makes it
 * a square for icon-only controls, which must carry an aria-label (and, when it helps, a <Tooltip>).
 */
export function botonClases(variant: Variant = 'primary', className?: string, icono = false) {
  return cn(
    'inline-flex min-h-9 items-center justify-center gap-1.5 rounded-control text-base font-semibold select-none pointer-coarse:min-h-11',
    icono ? 'min-w-9 px-0 pointer-coarse:min-w-11' : 'px-3 py-1',
    'transition-colors duration-150',
    'disabled:cursor-not-allowed disabled:opacity-50 aria-disabled:cursor-not-allowed aria-disabled:opacity-50',
    variants[variant],
    className,
  )
}
