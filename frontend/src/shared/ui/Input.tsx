import type { ComponentProps } from 'react'
import { cn } from '../lib/cn'

export function Input({ className, ...props }: ComponentProps<'input'>) {
  return (
    <input
      className={cn(
        'min-h-11 w-full rounded-lg border border-line bg-surface px-3 text-base text-ink',
        'placeholder:text-muted/70',
        'focus-visible:border-brand focus-visible:ring-2 focus-visible:ring-brand/30 focus-visible:outline-none',
        'disabled:cursor-not-allowed disabled:bg-canvas disabled:text-muted',
        'aria-invalid:border-danger',
        className,
      )}
      {...props}
    />
  )
}
