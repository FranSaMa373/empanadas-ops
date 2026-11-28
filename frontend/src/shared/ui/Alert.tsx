import type { ComponentProps } from 'react'
import { cn } from '../lib/cn'
import { IconoAlerta } from './icons'

/** A problem to act on: Danger on Danger Wash (4.8:1), always with the warning icon and words. */
export function Alert({ className, children, ...props }: ComponentProps<'div'>) {
  return (
    <div
      role="alert"
      className={cn(
        'flex items-start gap-2.5 rounded-panel border border-danger/30 bg-danger-wash px-3.5 py-3 text-base text-danger',
        className,
      )}
      {...props}
    >
      <IconoAlerta className="mt-0.5 size-4.5" />
      <div className="min-w-0">{children}</div>
    </div>
  )
}
