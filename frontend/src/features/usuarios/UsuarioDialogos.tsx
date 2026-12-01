import { useState } from 'react'
import type { FormEvent, ReactNode } from 'react'
import { useParams } from 'react-router'
import { mensajeDeError } from '../../shared/lib/errores'
import { useCerrarModal } from '../../shared/lib/useCerrarModal'
import { Alert } from '../../shared/ui/Alert'
import { CuerpoDialog, Dialog, SoloCerrar } from '../../shared/ui/Dialog'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Field } from '../../shared/ui/Field'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { useDialogo } from '../../shared/ui/useDialogo'
import { CuerpoFormulario, SelectorOpciones } from '../finanzas/CamposCosto'
import { LISTA_USUARIOS } from './AccionesUsuario'
import { CampoContrasenia } from './CampoContrasenia'
import { useCambiarRol, useCrearUsuario, usePonerPassword, useRenombrarUsuario, useUsuarios } from './queries'
import { ERROR_REPETIR, motivoNoCambiarRol } from './reglas'
import { etiquetaRol, type Rol, type Usuario } from './usuariosApi'

/** Route /configuracion/usuarios/nuevo. */
export function NuevoUsuarioDialogo() {
  const cerrar = useCerrarModal(LISTA_USUARIOS)
  return (
    <Dialog titulo="Nuevo usuario" descripcion="Entra con su email y esta contraseña." onCerrar={cerrar}>
      <NuevoForm />
    </Dialog>
  )
}

function NuevoForm() {
  const { marcarSucio, cerrar } = useDialogo()
  const crear = useCrearUsuario()
  const [email, setEmail] = useState('')
  const [nombre, setNombre] = useState('')
  const [rol, setRol] = useState<Rol>('EMPLEADO')
  const [password, setPassword] = useState('')

  const cambiar =
    <T,>(set: (v: T) => void) =>
    (v: T) => {
      marcarSucio()
      set(v)
    }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    try {
      await crear.mutateAsync({ email: email.trim(), nombre: nombre.trim(), rol, password })
      cerrar()
    } catch {
      // Rendered from crear.error below (rule, taken email).
    }
  }

  return (
    <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
      <CuerpoFormulario enviando={crear.isPending} accion="Crear usuario">
        <Field
          label="Email"
          type="email"
          required
          data-autofocus
          autoComplete="off"
          value={email}
          onChange={(e) => cambiar(setEmail)(e.target.value)}
        />
        <Field
          label="Alias"
          required
          maxLength={60}
          placeholder="Ej: Marcelo"
          autoComplete="off"
          value={nombre}
          onChange={(e) => cambiar(setNombre)(e.target.value)}
        />
        <SelectorOpciones label="Rol" value={rol} opciones={etiquetaRol} onChange={cambiar(setRol)} />
        <CampoContrasenia label="Contraseña inicial" required value={password} onChange={cambiar(setPassword)} />
        {crear.isError && <Alert>{mensajeDeError(crear.error)}</Alert>}
      </CuerpoFormulario>
    </form>
  )
}

/** The dialogs of one user: the id from the URL, the user from the list (its current version). */
function useUsuarioDeRuta() {
  const id = Number(useParams().id)
  const usuarios = useUsuarios()
  const usuario = usuarios.data?.find((u) => u.id === id)
  return { id, usuarios, usuario }
}

type ConUsuarioProps = {
  datos: ReturnType<typeof useUsuarioDeRuta>
  onCerrar: () => void
  children: (usuario: Usuario, lista: Usuario[]) => ReactNode
}

/** Skeleton while the list loads, an error (with retry) when it fails or the user does not exist. */
function ConUsuario({ datos, onCerrar, children }: ConUsuarioProps) {
  const { usuarios, usuario } = datos
  if (usuarios.isError) {
    return (
      <SoloCerrar onCerrar={onCerrar}>
        <ErrorState error={usuarios.error} title="No se pudo cargar el usuario" onRetry={() => void usuarios.refetch()} />
      </SoloCerrar>
    )
  }
  if (!usuarios.data) {
    return (
      <CuerpoDialog>
        <Cargando etiqueta="Cargando…">
          <Esqueleto className="h-24 w-full" />
        </Cargando>
      </CuerpoDialog>
    )
  }
  if (!usuario) {
    return (
      <SoloCerrar onCerrar={onCerrar}>
        <Alert>No existe el usuario.</Alert>
      </SoloCerrar>
    )
  }
  return <>{children(usuario, usuarios.data)}</>
}

/** Route /configuracion/usuarios/:id/alias. */
export function AliasUsuarioDialogo() {
  const cerrar = useCerrarModal(LISTA_USUARIOS)
  const datos = useUsuarioDeRuta()
  return (
    <Dialog titulo={datos.usuario ? `Alias de ${datos.usuario.nombre}` : 'Editar alias'} onCerrar={cerrar}>
      <ConUsuario datos={datos} onCerrar={cerrar}>
        {(u) => <AliasForm usuario={u} />}
      </ConUsuario>
    </Dialog>
  )
}

function AliasForm({ usuario }: { usuario: Usuario }) {
  const { marcarSucio, estaSucio, cerrar } = useDialogo()
  const renombrar = useRenombrarUsuario(usuario.id)
  const [nombre, setNombre] = useState(usuario.nombre)

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!estaSucio()) {
      cerrar()
      return
    }
    try {
      // The version of the list as it is now: after a 409 the refetch brings the new one.
      await renombrar.mutateAsync({ nombre: nombre.trim(), version: usuario.version })
      cerrar()
    } catch {
      // Rendered from renombrar.error below.
    }
  }

  return (
    <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
      <CuerpoFormulario enviando={renombrar.isPending} accion="Guardar">
        <Field
          label="Alias"
          required
          data-autofocus
          maxLength={60}
          hint={usuario.email}
          value={nombre}
          onChange={(e) => {
            marcarSucio()
            setNombre(e.target.value)
          }}
        />
        {renombrar.isError && <Alert>{mensajeDeError(renombrar.error)}</Alert>}
      </CuerpoFormulario>
    </form>
  )
}

/** Route /configuracion/usuarios/:id/rol. */
export function RolUsuarioDialogo({ yo }: { yo: number }) {
  const cerrar = useCerrarModal(LISTA_USUARIOS)
  const datos = useUsuarioDeRuta()
  const propio = datos.id === yo
  return (
    <Dialog
      titulo={datos.usuario ? `Rol de ${datos.usuario.nombre}` : 'Cambiar rol'}
      descripcion={propio ? 'Si cambiás tu rol, se cierra tu sesión.' : 'Al cambiarlo se cierran sus sesiones abiertas.'}
      onCerrar={cerrar}
    >
      <ConUsuario datos={datos} onCerrar={cerrar}>
        {(u, lista) => <RolForm usuario={u} lista={lista} />}
      </ConUsuario>
    </Dialog>
  )
}

function RolForm({ usuario, lista }: { usuario: Usuario; lista: Usuario[] }) {
  const { marcarSucio, cerrar } = useDialogo()
  const cambiar = useCambiarRol(usuario.id)
  const [rol, setRol] = useState<Rol>(usuario.rol)
  const bloqueo = motivoNoCambiarRol(usuario, lista)

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (rol === usuario.rol) {
      cerrar()
      return
    }
    try {
      await cambiar.mutateAsync({ rol, version: usuario.version })
      cerrar()
    } catch {
      // Rendered from cambiar.error below (stale version, last owner).
    }
  }

  return (
    <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
      <CuerpoFormulario enviando={cambiar.isPending} accion="Cambiar rol">
        <SelectorOpciones
          label="Rol"
          value={rol}
          opciones={etiquetaRol}
          hint={bloqueo ?? undefined}
          onChange={(v) => {
            marcarSucio()
            cambiar.reset()
            setRol(v)
          }}
        />
        {cambiar.isError && <Alert>{mensajeDeError(cambiar.error)}</Alert>}
      </CuerpoFormulario>
    </form>
  )
}

/** Route /configuracion/usuarios/:id/contrasenia: the owner sets a new password for someone. */
export function ContraseniaUsuarioDialogo({ yo }: { yo: number }) {
  const cerrar = useCerrarModal(LISTA_USUARIOS)
  const datos = useUsuarioDeRuta()
  const propio = datos.id === yo
  return (
    <Dialog
      titulo={datos.usuario ? `Contraseña nueva para ${datos.usuario.nombre}` : 'Contraseña nueva'}
      descripcion={propio ? 'Se cierran tus otras sesiones; esta sigue.' : 'Se cierran sus sesiones abiertas. Pasale la contraseña nueva.'}
      onCerrar={cerrar}
    >
      <ConUsuario datos={datos} onCerrar={cerrar}>
        {(u) => <ContraseniaForm usuario={u} />}
      </ConUsuario>
    </Dialog>
  )
}

function ContraseniaForm({ usuario }: { usuario: Usuario }) {
  const { marcarSucio, cerrar } = useDialogo()
  const poner = usePonerPassword(usuario.id)
  const [password, setPassword] = useState('')
  const [repetida, setRepetida] = useState('')
  const [errorRepetir, setErrorRepetir] = useState<string | null>(null)

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (password !== repetida) {
      setErrorRepetir(ERROR_REPETIR)
      return
    }
    try {
      await poner.mutateAsync({ password, version: usuario.version })
      cerrar()
    } catch {
      // Rendered from poner.error below (rule, stale version).
    }
  }

  return (
    <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
      <CuerpoFormulario enviando={poner.isPending} accion="Poner contraseña">
        <CampoContrasenia
          label="Contraseña nueva"
          required
          data-autofocus
          value={password}
          onChange={(v) => {
            marcarSucio()
            setErrorRepetir(null)
            setPassword(v)
          }}
        />
        <Field
          label="Repetila"
          type="password"
          autoComplete="new-password"
          required
          value={repetida}
          error={errorRepetir ?? undefined}
          onChange={(e) => {
            marcarSucio()
            setErrorRepetir(null)
            setRepetida(e.target.value)
          }}
        />
        {poner.isError && <Alert>{mensajeDeError(poner.error)}</Alert>}
      </CuerpoFormulario>
    </form>
  )
}
