import type { ComponentProps } from 'react'
import { cn } from '../lib/cn'

export function Alert({ className, ...props }: ComponentProps<'div'>) {
  return (
    <div
      role="alert"
      className={cn(
        'rounded-lg border border-danger/30 bg-danger/5 px-3 py-2 text-sm text-danger',
        className,
      )}
      {...props}
    />
  )
}
