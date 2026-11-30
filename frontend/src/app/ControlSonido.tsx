import { useSilenciado, silenciar } from '../features/pedidos/alertas/preferenciasSonido'
import { activarSonido, useSonidoDesbloqueado } from '../features/pedidos/alertas/sonido'
import { botonClases } from '../shared/ui/botonClases'
import { IconoSilencio, IconoSonido } from '../shared/ui/icons'
import { Tooltip } from '../shared/ui/Tooltip'

/**
 * The alert sounds in the top bar (S3): one icon to mute or unmute them on this device, and, while
 * the browser still blocks audio (no tap yet since the page loaded), "Activar sonido". Any tap on
 * the page unlocks it too; muted, there is nothing to unlock.
 */
export function ControlSonido() {
  const silenciado = useSilenciado()
  const desbloqueado = useSonidoDesbloqueado()
  const nombre = silenciado ? 'Quitar silencio' : 'Silenciar avisos'

  return (
    <div className="flex shrink-0 items-center gap-1" data-control-sonido>
      {!silenciado && !desbloqueado && (
        <Tooltip texto="El navegador necesita un toque para poder sonar" lado="abajo" alinear="fin">
          <button
            type="button"
            data-activar-sonido
            // Accent wash: it asks for something (a tap), unlike the quiet mute icon beside it.
            className={botonClases('ghost', 'bg-accent-wash text-sm text-accent! max-sm:px-2.5')}
            onClick={() => void activarSonido()}
          >
            <IconoSonido className="size-4.5" />
            <span className="max-sm:sr-only">Activar sonido</span>
          </button>
        </Tooltip>
      )}
      <Tooltip texto={nombre} lado="abajo" alinear="fin">
        <button
          type="button"
          data-silenciar
          data-silenciado={silenciado}
          aria-label={nombre}
          className={botonClases('ghost', silenciado ? 'text-soft' : undefined, true)}
          onClick={() => silenciar(!silenciado)}
        >
          {silenciado ? <IconoSilencio className="size-4.5" /> : <IconoSonido className="size-4.5" />}
        </button>
      </Tooltip>
    </div>
  )
}
