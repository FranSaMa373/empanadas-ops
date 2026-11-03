import type { ComponentProps } from 'react'
import { cn } from '../lib/cn'
import { IconoAlerta } from './icons'

export function Alert({ className, children, ...props }: ComponentProps<'div'>) {
  return (
    <div
      role="alert"
      className={cn(
        'flex items-start gap-3 rounded-control border border-danger bg-danger-wash px-4 py-3 text-sm text-danger',
        className,
      )}
      {...props}
    >
      <IconoAlerta className="mt-0.5 size-5" />
      <div className="min-w-0">{children}</div>
    </div>
  )
}
