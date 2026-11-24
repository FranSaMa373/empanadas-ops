import type { ComponentProps } from 'react'
import { cn } from '../lib/cn'
import { IconoAlerta } from './icons'

/** A problem to act on: a light Danger Wash strip, Danger text (≥4.8:1), always with the warning icon and words. */
export function Alert({ className, children, ...props }: ComponentProps<'div'>) {
  return (
    <div
      role="alert"
      className={cn(
        'flex items-start gap-2 rounded-control border border-danger/20 bg-danger-wash/60 px-3 py-2 text-sm text-danger',
        className,
      )}
      {...props}
    >
      <IconoAlerta className="mt-px size-4 shrink-0" />
      <div className="min-w-0">{children}</div>
    </div>
  )
}
