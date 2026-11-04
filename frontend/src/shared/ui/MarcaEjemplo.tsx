import { cn } from '../lib/cn'

/**
 * TEMPORARY. "Datos de ejemplo": marks a panel whose figures are fixed examples,
 * not the shop's real numbers (see features/inicio/datosDeEjemplo.ts).
 */
export function MarcaEjemplo({ className }: { className?: string }) {
  return (
    <span
      className={cn(
        'inline-flex items-center rounded-full bg-pastel px-2 py-0.5 text-xs font-semibold whitespace-nowrap text-bordo',
        className,
      )}
    >
      Datos de ejemplo
    </span>
  )
}
