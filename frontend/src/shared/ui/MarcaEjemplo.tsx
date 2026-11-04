import { cn } from '../lib/cn'

/**
 * TEMPORARY. "Datos de ejemplo": marks a panel whose figures are fixed examples,
 * not the shop's real numbers (see features/inicio/datosDeEjemplo.ts).
 */
export function MarcaEjemplo({ className }: { className?: string }) {
  return (
    <span
      className={cn(
        'inline-flex items-center rounded-full bg-accent-wash px-2.5 py-0.5 text-xs font-semibold text-accent',
        className,
      )}
    >
      Datos de ejemplo
    </span>
  )
}
