import { Outlet } from 'react-router'
import { cn } from '../../shared/lib/cn'
import { mensajeDeError } from '../../shared/lib/errores'
import { estadoModal } from '../../shared/lib/useCerrarModal'
import { Alert } from '../../shared/ui/Alert'
import { ButtonLink } from '../../shared/ui/Button'
import { ErrorState } from '../../shared/ui/ErrorState'
import { IconoMas } from '../../shared/ui/icons'
import { Insignia } from '../../shared/ui/Insignia'
import { ItemMovil, ListaMovil } from '../../shared/ui/ListaMovil'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { Cabecera, CabeceraTabla, Celda, Fila, GrupoFilas, Tabla } from '../../shared/ui/Tabla'
import { PestaniasConfiguracion } from '../configuracion/PestaniasConfiguracion'
import { AccionesUsuario, AliasUsuario, LISTA_USUARIOS, type AccionesUsuarios } from './AccionesUsuario'
import { useDesactivarUsuario, useReactivarUsuario, useUsuarios } from './queries'
import { etiquetaRol, type Usuario } from './usuariosApi'

/**
 * Route /configuracion/usuarios (Configuración › Usuarios, S4, S5), owner only: who can log in.
 * A shop has a handful of users, so the whole list comes at once. Create and the edits are dialogs
 * (child routes); deactivate asks first and reactivate does not.
 */
export function UsuariosPage({ yo }: { yo: number }) {
  const usuarios = useUsuarios()
  const desactivar = useDesactivarUsuario()
  const reactivar = useReactivarUsuario()
  const lista = usuarios.data ?? []

  const acciones: AccionesUsuarios = {
    lista,
    yo,
    ocupado: desactivar.isPending ? desactivar.variables : reactivar.isPending ? reactivar.variables : undefined,
    onActivo: (u, activar) => {
      desactivar.reset()
      reactivar.reset()
      if (activar) {
        void reactivar.mutateAsync(u.id).catch(() => undefined)
        return
      }
      const ok = window.confirm(`¿Desactivar a ${u.nombre}?\nNo va a poder entrar y se cierran sus sesiones abiertas.`)
      if (ok) void desactivar.mutateAsync(u.id).catch(() => undefined)
    },
  }
  const error = desactivar.error ?? reactivar.error

  return (
    <>
      <PageHeader
        title="Configuración"
        actions={
          <ButtonLink to={`${LISTA_USUARIOS}/nuevo`} state={estadoModal}>
            <IconoMas className="size-4.5" />
            Nuevo usuario
          </ButtonLink>
        }
      />
      <PestaniasConfiguracion />
      {error && <Alert className="mb-4">{mensajeDeError(error)}</Alert>}

      {usuarios.isPending ? (
        <Cargando etiqueta="Cargando usuarios…">
          <Esqueleto className="h-40 w-full" />
        </Cargando>
      ) : usuarios.isError ? (
        <ErrorState error={usuarios.error} title="No se pudieron cargar los usuarios" onRetry={() => void usuarios.refetch()} />
      ) : (
        <>
          <TablaUsuarios lista={lista} acciones={acciones} />
          <ListaUsuariosMovil lista={lista} acciones={acciones} />
        </>
      )}

      {/* nuevo, :id/alias, :id/rol and :id/contrasenia render their dialog here. */}
      <Outlet />
    </>
  )
}

type ListaProps = { lista: Usuario[]; acciones: AccionesUsuarios }

function Estado({ usuario }: { usuario: Usuario }) {
  return usuario.activo ? <Insignia tono="ok">Activo</Insignia> : <Insignia tono="apagada">Inactivo</Insignia>
}

function TablaUsuarios({ lista, acciones }: ListaProps) {
  return (
    <Tabla aria-label="Usuarios" soloEscritorio>
      <CabeceraTabla>
        <Fila>
          <Cabecera lado="principal">Alias</Cabecera>
          <Cabecera>Email</Cabecera>
          <Cabecera>Rol</Cabecera>
          <Cabecera>Estado</Cabecera>
          <Cabecera>Acciones</Cabecera>
        </Fila>
      </CabeceraTabla>
      {lista.map((u) => (
        <GrupoFilas key={u.id} data-usuario={u.id} className={cn(!u.activo && 'text-soft')}>
          <Fila>
            <Celda etiqueta="Alias" lado="principal" className="font-semibold">
              {u.nombre}
              {u.id === acciones.yo && <span className="ml-2 text-xs font-medium text-soft">(vos)</span>}
            </Celda>
            <Celda etiqueta="Email">{u.email}</Celda>
            <Celda etiqueta="Rol">{etiquetaRol[u.rol]}</Celda>
            <Celda etiqueta="Estado">
              <Estado usuario={u} />
            </Celda>
            <Celda className="py-1">
              <AccionesUsuario usuario={u} acciones={acciones} />
            </Celda>
          </Fila>
        </GrupoFilas>
      ))}
    </Tabla>
  )
}

/** Below 640px: alias and role, then the email, then the actions. */
function ListaUsuariosMovil({ lista, acciones }: ListaProps) {
  return (
    <ListaMovil aria-label="Usuarios">
      {lista.map((u) => (
        <ItemMovil key={u.id} className={cn(!u.activo && 'text-soft')}>
          <div className="flex items-start justify-between gap-3">
            <p className="min-w-0 font-semibold break-words">
              <AliasUsuario usuario={u} yo={acciones.yo} />
            </p>
            <p className="shrink-0 text-sm">{etiquetaRol[u.rol]}</p>
          </div>
          <p className="mt-0.5 truncate text-sm text-soft">{u.email}</p>
          <div className="mt-2">
            <AccionesUsuario usuario={u} acciones={acciones} />
          </div>
        </ItemMovil>
      ))}
    </ListaMovil>
  )
}
