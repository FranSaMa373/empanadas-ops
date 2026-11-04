import { cn } from '../lib/cn'

export type Variant = 'primary' | 'secondary' | 'ghost' | 'danger' | 'danger-quiet' | 'rail'

const variants: Record<Variant, string> = {
  primary: 'bg-bordo text-white hover:bg-bordo-strong active:bg-bordo-strong',
  secondary: 'border border-line-strong bg-panel text-ink hover:bg-wash active:bg-wash',
  ghost: 'text-ink hover:bg-wash active:bg-wash',
  danger: 'border border-danger bg-panel text-danger hover:bg-danger-wash active:bg-danger-wash',
  // A quiet row action: neutral border, danger ink (always with its icon and an accessible name).
  'danger-quiet': 'border border-line-strong bg-panel text-danger hover:border-danger hover:bg-danger-wash active:bg-danger-wash',
  // On the dark sidebar.
  rail: 'border border-rail-line text-rail-ink hover:bg-white/10 active:bg-white/10',
}

/**
 * One class string for buttons and for links that look like buttons.
 * Phones first: 44px touch targets; from 640px, 36px. `icono` makes it square
 * (44×44, then 36×36) for icon-only controls, which must carry an aria-label.
 */
export function botonClases(variant: Variant = 'primary', className?: string, icono = false) {
  return cn(
    'inline-flex min-h-11 items-center justify-center gap-1.5 rounded-control text-base font-semibold sm:min-h-9',
    icono ? 'min-w-11 px-0 sm:min-w-9' : 'px-3.5 py-1.5',
    'transition-colors duration-150',
    'disabled:cursor-not-allowed disabled:opacity-50 aria-disabled:cursor-not-allowed aria-disabled:opacity-50',
    variants[variant],
    className,
  )
}
