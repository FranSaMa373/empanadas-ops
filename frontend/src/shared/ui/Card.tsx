import type { ComponentProps } from 'react'
import { cn } from '../lib/cn'

/** A soft white panel with a 1px border. Never nest one inside another. */
export function Card({ className, ...props }: ComponentProps<'div'>) {
  return <div className={cn('rounded-panel border border-line bg-panel p-4 shadow-panel sm:p-5', className)} {...props} />
}
