import { useState } from 'react'
import type { FormEvent } from 'react'
import { ApiError } from '../../api/client'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { Field } from '../../shared/ui/Field'
import { Logo } from '../../shared/ui/Logo'

type Props = {
  onLogin: (email: string, password: string) => Promise<void>
  /** Why the last session ended, when the server closed it ("Tu sesión se cerró…"). */
  aviso?: string
}

export function LoginPage({ onLogin, aviso }: Props) {
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError(null)
    setEnviando(true)

    try {
      await onLogin(email.trim(), password)
    } catch (e) {
      if (e instanceof ApiError && e.status === 401) {
        setError('Email o contraseña incorrectos.')
      } else {
        setError(e instanceof Error ? e.message : 'No se pudo iniciar sesión.')
      }
    } finally {
      setEnviando(false)
    }
  }

  return (
    <main className="grid min-h-dvh place-items-center bg-page px-4 py-10 sm:px-6">
      <div className="w-full max-w-sm">
        <div className="mb-6 flex flex-col items-center text-center">
          <Logo className="size-11" />
          <h1 className="mt-3 text-xl font-semibold tracking-tight sm:text-2xl">La Casa de las Empanadas</h1>
          <p className="mt-1 text-sm text-soft">Ingresá con tu cuenta del local.</p>
        </div>

        <div className="rounded-panel border border-line bg-panel p-5 sm:p-6">
          <form onSubmit={handleSubmit} aria-label="Ingresar" className="space-y-4">
            {aviso && !error && (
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

            {error && <Alert>{error}</Alert>}

            <Button type="submit" className="w-full" disabled={enviando}>
              {enviando ? 'Ingresando…' : 'Ingresar'}
            </Button>
          </form>
        </div>

        <p className="mt-6 text-center text-xs text-soft">Gestión del local: compras, insumos y costos.</p>
      </div>
    </main>
  )
}
