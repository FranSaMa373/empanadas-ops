import { useState } from 'react'
import type { FormEvent } from 'react'
import { ApiError } from '../../api/client'
import { NOMBRE_LOCAL } from '../../app/local'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { Field } from '../../shared/ui/Field'
import { Logo } from '../../shared/ui/Logo'
import { PanelDemo, type UsuarioDemo } from './PanelDemo'

/** Build-time flag (S5): Vite inlines it, so without it the demo panel is left out of the bundle. */
const MODO_DEMO = import.meta.env.VITE_DEMO_MODE === 'true'

/** Who started the pending login: the form or one of the demo buttons. */
type Origen = 'form' | UsuarioDemo

type Props = {
  onLogin: (email: string, password: string) => Promise<void>
  /** Why the last session ended, when the server closed it ("Tu sesión se cerró…"). */
  aviso?: string
}

export function LoginPage({ onLogin, aviso }: Props) {
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<{ origen: Origen; texto: string } | null>(null)
  const [enviando, setEnviando] = useState<Origen | null>(null)

  /** The single login path for the form and the demo buttons: same onLogin, same messages. */
  async function entrar(origen: Origen, emailIngresado: string, passwordIngresada: string) {
    setError(null)
    setEnviando(origen)

    try {
      await onLogin(emailIngresado, passwordIngresada)
    } catch (e) {
      if (e instanceof ApiError && e.status === 401) {
        setError({ origen, texto: 'Email o contraseña incorrectos.' })
      } else {
        setError({ origen, texto: e instanceof Error ? e.message : 'No se pudo iniciar sesión.' })
      }
    } finally {
      setEnviando(null)
    }
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    void entrar('form', email.trim(), password)
  }

  const errorForm = error?.origen === 'form' ? error.texto : null

  return (
    <main className="grid min-h-dvh place-items-center bg-page px-4 py-10 sm:px-6">
      <div className="w-full max-w-sm">
        <div className="mb-6 flex flex-col items-center text-center">
          <Logo className="size-11" />
          <h1 className="mt-3 text-xl font-semibold tracking-tight sm:text-2xl">{NOMBRE_LOCAL}</h1>
          <p className="mt-1 text-sm text-soft">Ingresá con tu cuenta del local.</p>
        </div>

        <div className="rounded-panel border border-line bg-panel p-5 sm:p-6">
          <form onSubmit={handleSubmit} aria-label="Ingresar" className="space-y-4">
            {aviso && !errorForm && (
              <p role="status" className="text-sm text-soft">
                {aviso}
              </p>
            )}
            <Field
              label="Email"
              type="email"
              name="email"
              autoComplete="email"
              autoFocus
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
            />

            <Field
              label="Contraseña"
              type="password"
              name="password"
              autoComplete="current-password"
              required
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />

            {errorForm && <Alert>{errorForm}</Alert>}

            <Button type="submit" className="w-full" disabled={enviando !== null}>
              {enviando === 'form' ? 'Ingresando…' : 'Ingresar'}
            </Button>
          </form>
        </div>

        {MODO_DEMO && (
          <PanelDemo
            onEntrar={(usuario, emailDemo, passwordDemo) => void entrar(usuario, emailDemo, passwordDemo)}
            enviando={enviando === null ? null : enviando === 'form' ? 'otro' : enviando}
            error={error && error.origen !== 'form' ? error.texto : null}
          />
        )}

        <p className="mt-6 text-center text-xs text-soft">Gestión del local: compras, insumos y costos.</p>
      </div>
    </main>
  )
}
