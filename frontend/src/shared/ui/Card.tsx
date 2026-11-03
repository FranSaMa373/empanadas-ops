import type { ComponentProps } from 'react'
import { cn } from '../lib/cn'

/** A sheet of paper. Never nest one inside another. */
export function Card({ className, ...props }: ComponentProps<'div'>) {
  return (
    <div
      className={cn('rounded-slip border border-rule bg-sheet p-4 shadow-slip sm:p-6', className)}
      {...props}
    />
  )
}
