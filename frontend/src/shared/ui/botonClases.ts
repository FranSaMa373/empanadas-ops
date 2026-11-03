import { cn } from '../lib/cn'

export type Variant = 'primary' | 'secondary' | 'ghost' | 'danger' | 'rail'

const variants: Record<Variant, string> = {
  primary: 'bg-carbon text-white hover:bg-carbon-strong active:bg-carbon-strong',
  secondary: 'border border-rule-strong bg-sheet text-ink hover:bg-copy active:bg-copy',
  ghost: 'text-ink hover:bg-copy active:bg-copy',
  danger: 'border border-danger bg-sheet text-danger hover:bg-danger-wash active:bg-danger-wash',
  // On the dark sidebar.
  rail: 'border border-rail-line text-rail-ink hover:bg-white/10 active:bg-white/10',
}

/** One class string for buttons and for links that look like buttons. */
export function botonClases(variant: Variant = 'primary', className?: string) {
  return cn(
    'inline-flex min-h-11 items-center justify-center gap-2 rounded-md px-4 py-2 text-base font-semibold',
    'transition-colors duration-150',
    'disabled:cursor-not-allowed disabled:opacity-50 aria-disabled:cursor-not-allowed aria-disabled:opacity-50',
    variants[variant],
    className,
  )
}
