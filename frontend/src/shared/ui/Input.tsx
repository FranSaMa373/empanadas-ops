import type { ComponentProps } from 'react'
import { cn } from '../lib/cn'

export function Input({ className, ...props }: ComponentProps<'input'>) {
  return (
    <input
      className={cn(
        'min-h-12 w-full rounded-md border border-rule-strong bg-sheet px-3 text-base text-ink',
        'placeholder:text-soft',
        'transition-colors duration-150 focus-visible:border-carbon',
        'disabled:cursor-not-allowed disabled:bg-paper disabled:text-soft',
        'aria-invalid:border-danger',
        className,
      )}
      {...props}
    />
  )
}
