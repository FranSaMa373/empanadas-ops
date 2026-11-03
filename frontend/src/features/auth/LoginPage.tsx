import { useState } from 'react'
import type { FormEvent } from 'react'
import { ApiError } from '../../api/client'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { Field } from '../../shared/ui/Field'

type Props = {
  onLogin: (email: string, password: string) => Promise<void>
}

export function LoginPage({ onLogin }: Props) {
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
    <main className="grid min-h-dvh grid-rows-[auto_1fr] lg:grid-cols-2 lg:grid-rows-1">
      <div className="bg-rail px-6 py-6 text-rail-ink sm:px-10 lg:flex lg:flex-col lg:justify-end lg:p-14">
        <h1 className="cifra text-3xl font-bold sm:text-4xl lg:text-6xl">Empanadas Ops</h1>
        <p className="mt-2 max-w-sm text-base text-rail-soft lg:mt-4 lg:text-xl">
          Compras, insumos y costos del local, en un solo lugar.
        </p>
      </div>

      <div className="grid items-start justify-items-center px-4 pt-10 pb-8 sm:px-10 lg:items-center lg:p-14">
        <div className="w-full max-w-md">
          <h2 className="text-2xl font-bold tracking-tight">Ingresar</h2>
          <p className="mt-1 text-base text-soft">Ingresá con tu cuenta del local.</p>

          <form onSubmit={handleSubmit} className="mt-6 space-y-5">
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
      </div>
    </main>
  )
}
