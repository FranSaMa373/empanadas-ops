import type { ReactNode } from 'react'
import { cn } from '../lib/cn'

/** A quiet block that stands where content will be. */
export function Esqueleto({ className }: { className?: string }) {
  return <div aria-hidden="true" className={cn('rounded-control bg-wash motion-safe:animate-pulse', className)} />
}

/** Announces the loading state to assistive tech; the blocks themselves are hidden. */
export function Cargando({ etiqueta, children }: { etiqueta: string; children: ReactNode }) {
  return (
    <div role="status" aria-live="polite">
      <span className="sr-only">{etiqueta}</span>
      {children}
    </div>
  )
}
