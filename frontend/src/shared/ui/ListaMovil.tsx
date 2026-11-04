import type { ComponentProps } from 'react'
import { cn } from '../lib/cn'

/**
 * The phone layout of a list (below 640px): one compact row-card per record
 * inside a single panel, divided by lines. Hidden from 640px, where the
 * <Tabla soloEscritorio> takes over.
 */
export function ListaMovil({ className, ...props }: ComponentProps<'ul'>) {
  return <ul className={cn('divide-y divide-line rounded-panel border border-line bg-panel sm:hidden', className)} {...props} />
}

export function ItemMovil({ className, ...props }: ComponentProps<'li'>) {
  return <li className={cn('px-3 py-2.5', className)} {...props} />
}
