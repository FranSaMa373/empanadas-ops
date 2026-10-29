import { LoginPage } from '../features/auth/LoginPage'
import { useSesion } from '../features/auth/useSesion'
import { HomePage } from '../features/inicio/HomePage'
import { Button } from '../shared/ui/Button'
import { Card } from '../shared/ui/Card'

export default function App() {
  const { estado, iniciarSesion, cerrarSesion, reintentar } = useSesion()

  if (estado.fase === 'cargando') {
    return (
      <main className="grid min-h-dvh place-items-center p-6">
        <p className="text-sm text-muted">Cargando…</p>
      </main>
    )
  }

  if (estado.fase === 'error') {
    return (
      <main className="grid min-h-dvh place-items-center p-6">
        <Card className="w-full max-w-sm">
          <h1 className="text-lg font-semibold">No se pudo conectar</h1>
          <p className="mt-2 text-sm text-muted">{estado.mensaje}</p>
          <Button className="mt-4 w-full" onClick={reintentar}>
            Reintentar
          </Button>
        </Card>
      </main>
    )
  }

  if (estado.fase === 'anonimo') {
    return <LoginPage onLogin={iniciarSesion} />
  }

  return <HomePage usuario={estado.usuario} onLogout={cerrarSesion} />
}
