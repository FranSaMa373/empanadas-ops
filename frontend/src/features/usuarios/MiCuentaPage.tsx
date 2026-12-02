import { useState } from 'react'
import type { FormEvent, ReactNode } from 'react'
import type { Me } from '../../api/client'
import { mensajeDeError } from '../../shared/lib/errores'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { Card } from '../../shared/ui/Card'
import { Field } from '../../shared/ui/Field'
import { IconoCheck } from '../../shared/ui/icons'
import { PageHeader } from '../../shared/ui/PageHeader'
import { CampoContrasenia } from './CampoContrasenia'
import { useCambiarMiNombre, useCambiarMiPassword } from './queries'
import { ERROR_REPETIR } from './reglas'
import { etiquetaRol } from './usuariosApi'

/** Route /cuenta (S1, S2, S5), every user: the alias the shell shows and the own password. */
export function MiCuentaPage({ usuario }: { usuario: Me }) {
  return (
    <>
      <PageHeader title="Mi cuenta" description={`${usuario.email} · ${etiquetaRol[usuario.rol]}`} />
      <div className="grid max-w-3xl gap-4 md:grid-cols-2 md:items-start">
        <AliasForm usuario={usuario} />
        <PasswordForm />
      </div>
    </>
  )
}

function Seccion({ titulo, children }: { titulo: string; children: ReactNode }) {
  return (
    <Card>
      <h2 className="mb-3 text-base font-semibold">{titulo}</h2>
      {children}
    </Card>
  )
}

function Listo({ children }: { children: ReactNode }) {
  return (
    <p role="status" className="flex items-center gap-1.5 text-sm font-semibold text-ok">
      <IconoCheck className="size-4" />
      {children}
    </p>
  )
}

function AliasForm({ usuario }: { usuario: Me }) {
  const guardar = useCambiarMiNombre()
  const [nombre, setNombre] = useState(usuario.nombre)

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    try {
      await guardar.mutateAsync(nombre.trim())
    } catch {
      // Rendered from guardar.error below.
    }
  }

  return (
    <Seccion titulo="Alias">
      <form onSubmit={handleSubmit} className="space-y-3" aria-label="Alias">
        <Field
          label="Cómo te ve el sistema"
          hint="El que aparece en el menú. Entrás siempre con tu email."
          required
          maxLength={60}
          autoComplete="nickname"
          value={nombre}
          onChange={(e) => {
            guardar.reset()
            setNombre(e.target.value)
          }}
        />
        {guardar.isError && <Alert>{mensajeDeError(guardar.error)}</Alert>}
        {guardar.isSuccess && <Listo>Alias guardado.</Listo>}
        <Button type="submit" disabled={guardar.isPending || nombre.trim() === usuario.nombre}>
          {guardar.isPending ? 'Guardando…' : 'Guardar alias'}
        </Button>
      </form>
    </Seccion>
  )
}

function PasswordForm() {
  const cambiar = useCambiarMiPassword()
  const [actual, setActual] = useState('')
  const [nueva, setNueva] = useState('')
  const [repetida, setRepetida] = useState('')
  const [errorRepetir, setErrorRepetir] = useState<string | null>(null)

  const editar = (set: (v: string) => void) => (v: string) => {
    cambiar.reset()
    setErrorRepetir(null)
    set(v)
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (nueva !== repetida) {
      setErrorRepetir(ERROR_REPETIR)
      return
    }
    try {
      await cambiar.mutateAsync({ actual, nueva })
      setActual('')
      setNueva('')
      setRepetida('')
    } catch {
      // Rendered from cambiar.error below (wrong current password, the S3 rule).
    }
  }

  return (
    <Seccion titulo="Contraseña">
      <form onSubmit={handleSubmit} className="space-y-3" aria-label="Contraseña">
        <Field
          label="Contraseña actual"
          type="password"
          autoComplete="current-password"
          required
          value={actual}
          onChange={(e) => editar(setActual)(e.target.value)}
        />
        <CampoContrasenia label="Nueva contraseña" required value={nueva} onChange={editar(setNueva)} />
        <Field
          label="Repetí la nueva"
          type="password"
          autoComplete="new-password"
          required
          value={repetida}
          error={errorRepetir ?? undefined}
          onChange={(e) => editar(setRepetida)(e.target.value)}
        />
        {cambiar.isError && <Alert>{mensajeDeError(cambiar.error)}</Alert>}
        {cambiar.isSuccess && <Listo>Contraseña cambiada. Se cerraron tus otras sesiones.</Listo>}
        <Button type="submit" disabled={cambiar.isPending}>
          {cambiar.isPending ? 'Guardando…' : 'Cambiar contraseña'}
        </Button>
      </form>
    </Seccion>
  )
}
