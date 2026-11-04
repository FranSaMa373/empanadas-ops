import type { ComponentProps } from 'react'
import { cn } from '../lib/cn'
import { IconoAlerta } from './icons'

export function Alert({ className, children, ...props }: ComponentProps<'div'>) {
  return (
    <div
      role="alert"
      className={cn(
        'flex items-start gap-2.5 rounded-control border border-danger bg-danger-wash px-3 py-2.5 text-base text-danger',
        className,
      )}
      {...props}
    >
      <IconoAlerta className="mt-0.5 size-4.5" />
      <div className="min-w-0">{children}</div>
    </div>
  )
}
