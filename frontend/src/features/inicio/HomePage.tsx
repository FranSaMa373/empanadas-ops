import { useState } from 'react'
import type { Me } from '../../api/client'
import { Button } from '../../shared/ui/Button'
import { Card } from '../../shared/ui/Card'

type Props = {
  usuario: Me
  onLogout: () => Promise<void>
}

export function HomePage({ usuario, onLogout }: Props) {
  const [saliendo, setSaliendo] = useState(false)

  async function handleLogout() {
    setSaliendo(true)
    try {
      await onLogout()
    } finally {
      setSaliendo(false)
    }
  }

  return (
    <div className="min-h-dvh">
      <header className="border-b border-line bg-surface">
        <div className="mx-auto flex max-w-3xl items-center justify-between gap-4 px-6 py-3">
          <div>
            <p className="text-sm font-semibold">Empanadas Ops</p>
            <p className="text-xs text-muted">
              {usuario.nombre} · {usuario.rol}
            </p>
          </div>

          <Button variant="ghost" onClick={handleLogout} disabled={saliendo}>
            {saliendo ? 'Saliendo…' : 'Salir'}
          </Button>
        </div>
      </header>

      <main className="mx-auto max-w-3xl px-6 py-10">
        <h1 className="text-2xl font-semibold tracking-tight">Hoy</h1>
        <p className="mt-1 text-sm text-muted">Acá va a vivir el tablero de pedidos.</p>

        <Card className="mt-6">
          <p className="text-sm text-muted">
            R0 completo: login, sesión y contrato de API funcionando.
          </p>
        </Card>
      </main>
    </div>
  )
}
