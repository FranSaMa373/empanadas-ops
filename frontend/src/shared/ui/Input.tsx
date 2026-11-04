import type { ComponentProps } from 'react'
import { cn } from '../lib/cn'
import { claseControl } from './controlClases'

export function Input({ className, ...props }: ComponentProps<'input'>) {
  return <input className={cn(claseControl, 'placeholder:text-soft aria-invalid:border-danger', className)} {...props} />
}
