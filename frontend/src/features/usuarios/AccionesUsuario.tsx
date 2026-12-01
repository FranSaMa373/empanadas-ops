import { estadoModal } from '../../shared/lib/useCerrarModal'
import { AccionFila, AccionFilaLink, AccionesFila } from '../../shared/ui/AccionFila'
import { Insignia } from '../../shared/ui/Insignia'
import { IconoAnular, IconoEditar, IconoLlave, IconoPersonas, IconoReactivar } from '../../shared/ui/icons'
import { motivoNoCambiarRol, motivoNoDesactivar } from './reglas'
import type { Usuario } from './usuariosApi'

export const LISTA_USUARIOS = '/configuracion/usuarios'

export type AccionesUsuarios = {
  /** The whole list: the guards count the active owners. */
  lista: Usuario[]
  /** The logged-in user's id. */
  yo: number
  /** The id with a deactivate/reactivate in flight. */
  ocupado: number | undefined
  onActivo: (usuario: Usuario, activar: boolean) => void
}

/** The alias, plus "Vos" on your own row and "Inactivo" when it cannot log in. */
export function AliasUsuario({ usuario, yo }: { usuario: Usuario; yo: number }) {
  return (
    <span className="inline-flex flex-wrap items-center gap-x-2 gap-y-1">
      {usuario.nombre}
      {usuario.id === yo && <span className="text-xs font-medium text-soft">(vos)</span>}
      {!usuario.activo && <Insignia tono="apagada">Inactivo</Insignia>}
    </span>
  )
}

/**
 * Row actions (the shared quiet AccionFila): alias, role, new password, deactivate / reactivate.
 * What the backend would refuse (yourself, the last active owner) is aria-disabled with the reason
 * as its tooltip; the server still decides and its 409 is shown.
 */
export function AccionesUsuario({ usuario, acciones }: { usuario: Usuario; acciones: AccionesUsuarios }) {
  const { lista, yo } = acciones
  const ocupado = acciones.ocupado === usuario.id
  const ruta = (sufijo: string) => `${LISTA_USUARIOS}/${usuario.id}${sufijo}`
  const noRol = motivoNoCambiarRol(usuario, lista)
  const noDesactivar = motivoNoDesactivar(usuario, lista, yo)
  return (
    <AccionesFila>
      <AccionFilaLink
        to={ruta('/alias')}
        state={estadoModal}
        pista="Editar alias"
        nombre={`Editar el alias de ${usuario.nombre}`}
        icono={<IconoEditar className="size-4.5" />}
      />
      {noRol ? (
        // aria-disabled, not disabled: it keeps focus so the tooltip can explain why.
        <AccionFila aria-disabled pista={noRol} nombre={`Cambiar el rol de ${usuario.nombre}: ${noRol}`} icono={<IconoPersonas className="size-4.5" />} />
      ) : (
        <AccionFilaLink
          to={ruta('/rol')}
          state={estadoModal}
          pista="Cambiar rol"
          nombre={`Cambiar el rol de ${usuario.nombre}`}
          icono={<IconoPersonas className="size-4.5" />}
        />
      )}
      <AccionFilaLink
        to={ruta('/contrasenia')}
        state={estadoModal}
        pista="Poner contraseña nueva"
        nombre={`Poner una contraseña nueva a ${usuario.nombre}`}
        icono={<IconoLlave className="size-4.5" />}
      />
      {!usuario.activo ? (
        <AccionFila
          pista={ocupado ? 'Reactivando…' : 'Reactivar'}
          nombre={ocupado ? `Reactivando a ${usuario.nombre}` : `Reactivar a ${usuario.nombre}`}
          icono={<IconoReactivar className="size-4.5" />}
          disabled={ocupado}
          onClick={() => acciones.onActivo(usuario, true)}
        />
      ) : noDesactivar ? (
        <AccionFila
          aria-disabled
          peligro
          pista={noDesactivar}
          nombre={`Desactivar a ${usuario.nombre}: ${noDesactivar}`}
          icono={<IconoAnular className="size-4.5" />}
        />
      ) : (
        <AccionFila
          peligro
          pista={ocupado ? 'Desactivando…' : 'Desactivar'}
          nombre={ocupado ? `Desactivando a ${usuario.nombre}` : `Desactivar a ${usuario.nombre}`}
          icono={<IconoAnular className="size-4.5" />}
          disabled={ocupado}
          onClick={() => acciones.onActivo(usuario, false)}
        />
      )}
    </AccionesFila>
  )
}
