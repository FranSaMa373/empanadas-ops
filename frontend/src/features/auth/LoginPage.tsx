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
    <main className="grid min-h-dvh grid-rows-[auto_1fr] lg:grid-cols-[minmax(0,5fr)_minmax(0,6fr)] lg:grid-rows-1">
      <div data-rail className="bg-rail px-5 py-5 text-rail-ink sm:px-10 sm:py-8 lg:flex lg:flex-col lg:justify-between lg:p-12">
        <div className="flex items-center gap-2.5">
          <span
            aria-hidden="true"
            className="grid size-8 shrink-0 place-items-center rounded-control bg-pastel text-sm font-bold tracking-tight text-bordo"
          >
            CE
          </span>
          <p className="text-sm font-semibold text-rail-soft">Empanadas Ops</p>
        </div>
        <div className="mt-5 lg:mt-0">
          <h1 className="text-2xl font-semibold tracking-tight sm:text-3xl lg:text-[2rem] lg:leading-tight">
            La Casa de las Empanadas
          </h1>
          <p className="mt-1.5 max-w-sm text-sm text-rail-soft sm:text-base">
            Gestión del local: compras, insumos y costos, en un solo lugar.
          </p>
        </div>
      </div>

      <div className="grid items-start justify-items-center bg-page px-3 pt-6 pb-8 sm:px-10 sm:pt-12 lg:items-center lg:p-12">
        <div className="w-full max-w-sm rounded-panel border border-line bg-panel p-5 sm:p-6">
          <h2 className="text-xl font-semibold tracking-tight">Ingresar</h2>
          <p className="mt-0.5 text-sm text-soft">Ingresá con tu cuenta del local.</p>

          <form onSubmit={handleSubmit} className="mt-5 space-y-4">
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
