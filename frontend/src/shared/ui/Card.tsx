import type { ComponentProps } from 'react'
import { cn } from '../lib/cn'

/** A cream panel one tone step above the page, with a quiet 1px line. Never nest one inside another. */
export function Card({ className, ...props }: ComponentProps<'div'>) {
  return <div className={cn('rounded-panel border border-line bg-panel p-3.5 sm:p-4', className)} {...props} />
}
