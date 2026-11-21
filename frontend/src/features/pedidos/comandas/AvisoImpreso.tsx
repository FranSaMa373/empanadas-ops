import { cn } from '../../../shared/lib/cn'
import { Button } from '../../../shared/ui/Button'
import { IconoCerrar } from '../../../shared/ui/icons'
import { descartarAvisoImpresion, useAvisoImpresion } from '../toma/avisoImpresion'

/**
 * "Pedido N° X impreso" on the Pedidos page after the Tomar pedido dialog closed (S13 a), with the
 * order's stock warnings if any. Stays until dismissed with the X (icon only, S11 d) or replaced by
 * the next print.
 */
export function AvisoImpreso() {
  const aviso = useAvisoImpresion()
  if (!aviso) return null
  return (
    <div
      role="status"
      data-aviso-impreso
      className={cn(
        'flex items-start gap-2 rounded-control border py-1 pr-1 pl-3 text-base',
        aviso.tono === 'ok' ? 'border-ok bg-ok-wash text-ok' : 'border-accent bg-accent-wash text-accent',
      )}
    >
      <div className="min-w-0 flex-1 py-1.5">
        <p className="font-semibold">{aviso.texto}</p>
        {aviso.avisosStock.length > 0 && (
          <ul className="mt-0.5 list-disc pl-5 text-sm">
            {aviso.avisosStock.map((texto) => (
              <li key={texto}>{texto}</li>
            ))}
          </ul>
        )}
      </div>
      <Button
        variant="ghost"
        icono
        className="shrink-0 text-current sm:min-h-11 sm:min-w-11"
        aria-label="Descartar aviso"
        title="Descartar aviso"
        onClick={descartarAvisoImpresion}
      >
        <IconoCerrar className="size-5" />
      </Button>
    </div>
  )
}
