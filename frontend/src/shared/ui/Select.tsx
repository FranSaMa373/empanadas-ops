import type { ComponentProps } from 'react'
import { cn } from '../lib/cn'
import { claseControl } from './controlClases'

export function Select({ className, ...props }: ComponentProps<'select'>) {
  return <select className={cn(claseControl, className)} {...props} />
}
