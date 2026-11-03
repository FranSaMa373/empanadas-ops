import { cn } from '../lib/cn'

export type Variant = 'primary' | 'secondary' | 'ghost' | 'danger' | 'rail'

const variants: Record<Variant, string> = {
  // Primary actions are 44px tall (min-h-11); the rest are 40px.
  primary: 'min-h-11 bg-navy text-white hover:bg-navy-strong active:bg-navy-strong',
  secondary: 'min-h-10 border border-line-strong bg-panel text-ink hover:bg-wash active:bg-wash',
  ghost: 'min-h-10 text-ink hover:bg-wash active:bg-wash',
  danger: 'min-h-10 border border-danger bg-panel text-danger hover:bg-danger-wash active:bg-danger-wash',
  // On the dark sidebar.
  rail: 'min-h-10 border border-rail-line text-rail-ink hover:bg-white/10 active:bg-white/10',
}

/** One class string for buttons and for links that look like buttons. */
export function botonClases(variant: Variant = 'primary', className?: string) {
  return cn(
    'inline-flex items-center justify-center gap-2 rounded-control px-4 py-2 text-sm font-semibold',
    'transition-colors duration-150',
    'disabled:cursor-not-allowed disabled:opacity-50 aria-disabled:cursor-not-allowed aria-disabled:opacity-50',
    variants[variant],
    className,
  )
}
